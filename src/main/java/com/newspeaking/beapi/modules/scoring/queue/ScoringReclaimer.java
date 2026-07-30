package com.newspeaking.beapi.modules.scoring.queue;

import com.newspeaking.beapi.config.QueueRedis;
import com.newspeaking.beapi.modules.scoring.config.ScoringQueueProperties;
import com.newspeaking.beapi.modules.scoring.service.ScoringService;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class ScoringReclaimer {

    private static final String DLQ = "scoring:jobs:dlq";

    private final StringRedisTemplate redis;
    private final ScoringService scoringService;
    private final ScoringQueue queue;

    private final int maxDelivery;
    private final long reclaimIdleMs;
    private final boolean consumerEnabled;

    /**
     * @param redis          큐 전용 Redis 템플릿
     * @param scoringService 이력을 FAILED 로 확정할 때 쓰는 서비스
     * @param queue          레코드 처리·역직렬화·인스턴스 식별을 공유하는 큐
     * @param properties     재전달 한도·회수 유휴 시간·소비 활성화 설정
     */
    public ScoringReclaimer(@QueueRedis StringRedisTemplate redis,
                            ScoringService scoringService, ScoringQueue queue,
                            ScoringQueueProperties properties) {
        this.redis = redis;
        this.scoringService = scoringService;
        this.queue = queue;
        this.maxDelivery = properties.maxDelivery();
        this.reclaimIdleMs = properties.reclaimIdleMs();
        this.consumerEnabled = properties.consumerEnabled();
    }

    /**
     * 미확인 메시지 회수 스케줄러. 10초 주기로 실행되며, {@code @SchedulerLock} 으로
     * 다중 인스턴스에서도 한 순간 하나만 회수를 수행한다. producer 전용이면 건너뛴다.
     */
    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    @SchedulerLock(name = "scoringReclaimer", lockAtMostFor = "PT30S", lockAtLeastFor = "PT1S")
    public void reclaim() {
        if (!consumerEnabled) {
            return;
        }
        try {
            reclaimStuck();
        } catch (Exception e) {
            log.error("[Scoring][queue] 회수 오류", e);
        }
    }

    /**
     * 미확인 목록을 훑어, 마지막 전달 이후 유휴 시간이 임계치를 넘긴 메시지를 처리한다.
     * 전달 횟수가 {@code maxDelivery} 를 넘으면 DLQ 로 보내고, 그 외에는 회수해 재처리한다.
     */
    private void reclaimStuck() {
        PendingMessages pending = redis.opsForStream().pending(ScoringQueue.KEY, ScoringQueue.GROUP, Range.unbounded(), 100L);
        for (PendingMessage pm : pending) {
            if (pm.getElapsedTimeSinceLastDelivery().toMillis() < reclaimIdleMs) {
                continue;
            }
            RecordId id = pm.getId();
            if (pm.getTotalDeliveryCount() > maxDelivery) {
                moveToDlq(id);
            } else {
                reclaimAndProcess(id);
            }
        }
    }

    /**
     * 유휴 상태로 멈춘 메시지의 소유권을 회수자로 가져와 다시 처리한다.
     *
     * @param id 회수할 메시지 식별자
     */
    private void reclaimAndProcess(RecordId id) {
        List<MapRecord<String, Object, Object>> claimed = redis.opsForStream().claim(
                ScoringQueue.KEY, ScoringQueue.GROUP, "reclaimer-" + queue.instanceId(), Duration.ofMillis(reclaimIdleMs), id);
        claimed.forEach(queue::process);
    }

    /**
     * 재전달 한도를 초과한 메시지를 DLQ 스트림으로 옮기고 원본을 확인·삭제한다.
     * 원본 이력은 FAILED 로 확정하며, 확정에 실패하면 이동을 미뤄 다음 주기에 재시도한다.
     *
     * @param id DLQ 로 보낼 메시지 식별자
     */
    private void moveToDlq(RecordId id) {
        List<MapRecord<String, Object, Object>> body = redis.opsForStream()
                .range(ScoringQueue.KEY, Range.closed(id.getValue(), id.getValue()));
        if (body != null && !body.isEmpty()) {
            MapRecord<String, Object, Object> record = body.getFirst();
            Long learnHistoryId = null;
            try {
                learnHistoryId = queue.parseJob(record).learnHistoryId();
            } catch (Exception e) {
                log.error("[Scoring][queue] DLQ 대상 파싱 불가 id={}", id, e);
            }
            if (learnHistoryId != null) {
                try {
                    scoringService.fail(learnHistoryId);
                } catch (Exception e) {
                    log.error("[Scoring][queue] 이력 FAILED 반영 실패 — 다음 주기에 재시도 id={}", id, e);
                    return;
                }
            }
            redis.opsForStream().add(DLQ, record.getValue());
        }
        redis.opsForStream().acknowledge(ScoringQueue.KEY, ScoringQueue.GROUP, id);
        redis.opsForStream().delete(ScoringQueue.KEY, id);
        log.warn("[Scoring][queue] 재전달 {}회 초과 → DLQ 이동 id={}", maxDelivery, id);
    }
}
