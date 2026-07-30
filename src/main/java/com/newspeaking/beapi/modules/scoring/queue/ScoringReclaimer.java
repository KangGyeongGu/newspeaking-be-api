package com.newspeaking.beapi.modules.scoring.queue;

import com.newspeaking.beapi.config.QueueRedis;
import com.newspeaking.beapi.modules.scoring.config.ScoringQueueProperties;
import com.newspeaking.beapi.modules.scoring.service.ScoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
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
@RequiredArgsConstructor
public class ScoringReclaimer {

    private static final String DLQ = "scoring:jobs:dlq";

    @QueueRedis private final StringRedisTemplate redis;
    private final ScoringService scoringService;
    private final ScoringQueue queue;
    private final ScoringQueueProperties properties;

    /**
     * 미확인 메시지 회수 스케줄러
     */
    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    @SchedulerLock(name = "scoringReclaimer", lockAtMostFor = "PT30S", lockAtLeastFor = "PT1S")
    public void reclaim() {
        if (!properties.consumerEnabled()) return;

        try {
            reclaimStuck();
        } catch (Exception e) {
            log.error("[SCORING][QUEUE] 회수 오류", e);
        }
    }

    /**
     * 미확인 목록을 훑어, 마지막 전달 이후 유휴 시간이 임계치를 넘긴 메시지를 처리한다.
     * 전달 횟수가 {@code maxDelivery} 를 넘으면 DLQ 로 보내고, 그 외에는 회수해 재처리한다.
     */
    private void reclaimStuck() {
        PendingMessages pending = redis.opsForStream().pending(ScoringQueue.KEY, ScoringQueue.GROUP, Range.unbounded(), 100L);
        for (PendingMessage pm : pending) {
            if (pm.getElapsedTimeSinceLastDelivery().toMillis() < properties.reclaimIdleMs()) continue;

            RecordId id = pm.getId();
            if (pm.getTotalDeliveryCount() > properties.maxDelivery()) {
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
                ScoringQueue.KEY, ScoringQueue.GROUP, "reclaimer-" + queue.instanceId(), Duration.ofMillis(properties.reclaimIdleMs()), id);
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
                log.error("[SCORING][QUEUE] DLQ 대상 파싱 불가 id={}", id, e);
            }
            if (learnHistoryId != null) {
                try {
                    scoringService.fail(learnHistoryId);
                } catch (Exception e) {
                    log.error("[SCORING][QUEUE] 이력 FAILED 반영 실패 — 다음 주기에 재시도 id={}", id, e);
                    return;
                }
            }
            redis.opsForStream().add(DLQ, record.getValue());
        }
        redis.opsForStream().acknowledge(ScoringQueue.KEY, ScoringQueue.GROUP, id);
        redis.opsForStream().delete(ScoringQueue.KEY, id);
        log.warn("[SCORING][QUEUE] 재전달 {}회 초과 → DLQ 이동 id={}", properties.maxDelivery(), id);
    }
}
