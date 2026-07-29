package com.newspeaking.beapi.modules.scoring.queue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.newspeaking.beapi.modules.scoring.config.ScoringQueueProperties;
import com.newspeaking.beapi.modules.scoring.service.ScoringService;
import com.newspeaking.beapi.modules.scoring.web.request.SubmitScoreRequest;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class ScoringQueue {

    private static final String KEY = "scoring:jobs";
    private static final String GROUP = "scoring-workers";
    private static final String DLQ = "scoring:jobs:dlq";
    private static final String FIELD = "job";
    private static final Duration BLOCK = Duration.ofSeconds(2);
    private static final Duration RECLAIM_INTERVAL = Duration.ofSeconds(10);
    private static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(5);

    private record Job(Long learnHistoryId, SubmitScoreRequest request) {
    }

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final ScoringService scoringService;

    private final int workerCount;
    private final int maxDelivery;
    private final long reclaimIdleMs;
    private final boolean consumerEnabled;

    private volatile boolean running;
    private final List<Thread> threads = new ArrayList<>();

    public ScoringQueue(
            @Qualifier("queueStringRedisTemplate") StringRedisTemplate stringRedisTemplate,
            ObjectMapper objectMapper,
            ScoringService scoringService,
            ScoringQueueProperties properties
    ) {
        this.redisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.scoringService = scoringService;
        this.workerCount = properties.workers();
        this.maxDelivery = properties.maxDelivery();
        this.reclaimIdleMs = properties.reclaimIdleMs();
        this.consumerEnabled = properties.consumerEnabled();
    }

    /**
     * 채점 작업을 스트림에 적재한다.
     *
     * @param learnHistoryId         채점 대상 학습 이력 식별자
     * @param request                AI 채점에 전달할 제출 요청
     * @throws IllegalStateException 직렬화 또는 스트림 적재에 실패한 경우
     * */
    public void enqueue(Long learnHistoryId, SubmitScoreRequest request) {
        try {
            String json = objectMapper.writeValueAsString(new Job(learnHistoryId, request));
            redisTemplate.opsForStream().add(KEY, Map.of(FIELD, json));
        } catch (Exception ex) {
            throw new IllegalStateException("채점 작업 큐 적재 실패", ex);
        }
    }

    /**
     * 빈 초기화 시 컨슈머 그룹을 보장하고 소비 워커와 회수자 스레드를 기동한다.
     * {@code consumer-enabled} 가 false 이면 적재만 수행하는 producer 전용으로 둔다.
     * */
    @PostConstruct
    void start() {
        if (!consumerEnabled) {
            log.info("[SCORING][QUEUE] consumer-enabled=false -> producer 전용(컨슈머 미기동)");
            return;
        }

        ensureGroup();
        running = true;
        for (int i = 0; i < workerCount; i++) {
            String consumer = "worker-" + i;
            Thread thread = new Thread(() -> consumeLoop(consumer), "scoring-queue-" + consumer);
            thread.setDaemon(true);
            thread.start();
            threads.add(thread);
        }

        Thread reclaimer = new Thread(this::reclaimLoop, "scoring-queue-reclaimer");
        reclaimer.setDaemon(true);
        reclaimer.start();
        threads.add(reclaimer);
        log.info("[SCORING][QUEUE] 컨슈머 {}개 + 회수자 시작 stream={} group={}", workerCount, KEY, GROUP);
    }

    /**
     * 빈 소멸 시 소비 및 회수 루프를 중단하고, 각 스레드가 종료될 때까지 최대 {@code SHUTDOWN_WAIT} 동안 대기한다.
     * */
    @PreDestroy
    void stop() {
        running = false;
        threads.forEach(Thread::interrupt);
        for (Thread thread : threads) {
            try {
                thread.join(SHUTDOWN_WAIT.toMillis());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    /**
     * 스트림에 컨슈머 그룹을 생성한다.
     * 스트림이 이미 존재하면 무시하고, 없으면 함께 생성한다.
     * */
    private void ensureGroup() {
        try {
            redisTemplate.execute((RedisConnection connection) -> {
                connection.streamCommands().xGroupCreate(KEY.getBytes(), GROUP, ReadOffset.from("0"), true);
                return null;
            });
        } catch (Exception ex) {
            log.debug("[SCORING][QUEUE] 그룹이 이미 존재하거나 생성 스킵: {}", ex.getMessage());
        }
    }

    /**
     * 단일 소비 워커 루프.
     * 컨슈머 그룹에서 메시지를 블로킹 읽기로 받아 처리하며,
     * 오류가 나도 실행 중이면 잠시 뒤 재시도한다.
     *
     * @param consumer 그룹 내 컨슈머 이름
     * */
    private void consumeLoop(String consumer) {
        while (running) {
            try {
                List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream().read(
                        Consumer.from(GROUP, consumer),
                        StreamReadOptions.empty().count(1).block(BLOCK),
                        StreamOffset.create(KEY, ReadOffset.lastConsumed()));

                if (records != null) {
                    records.forEach(this::process);
                }
            } catch (Exception ex) {
                if (!running || Thread.currentThread().isInterrupted()) break;
                log.error("[SCORING][QUEUE] 소비 루프 오류", ex);

                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    /**
     * 메시지 하나를 채점 처리하고 성공 시 확인(ACK) 및 삭제한다.
     * 처리 중 예외 발생 시 회수 및 재전달 대상이 되도록 한다.
     *
     * @param record 스트림에서 읽은 채점 작업 메시지
     * */
    private void process(MapRecord<String, Object, Object> record) {
        try {
            Job job = parseJob(record);
            scoringService.complete(job.learnHistoryId(), job.request());
            redisTemplate.opsForStream().acknowledge(KEY, GROUP, record.getId());
            redisTemplate.opsForStream().delete(KEY, record.getId());
            log.info("[SCORING][QUEUE] 완료 learnHistoryId={} id={}", job.learnHistoryId(), record.getId());
        } catch (Exception ex) {
            log.error("[SCORING][QUEUE] 처리 실패 id={}", record.getId(), ex);
        }
    }

    /**
     * 스트림 메시지의 본문 필드를 {@link Job} 으로 역직렬화한다.
     *
     * @param record 스트림 메시지
     * @return 역직렬화한 채점 작업
     * @throws Exception 본문 JSON 을 역직렬화하지 못한 경우
     * */
    private Job parseJob(MapRecord<String, Object, Object> record) throws Exception {
        return objectMapper.readValue((String) record.getValue().get(FIELD), Job.class);
    }

    /**
     * 회수자 루프.
     * {@code RECLAIM_INTERVAL} 주기로 미확인 메시지를 점검한다.
     * */
    private void reclaimLoop() {
        while (running) {
            try {
                Thread.sleep(RECLAIM_INTERVAL.toMillis());
                reclaimStuck();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception ex) {
                log.error("[SCORING][QUEUE] 회수 루프 오류", ex);
            }
        }
    }

    /**
     * 미확인 목록을 훑어, 마지막 전달 이후 유휴 시간이 임계치를 넘긴 메시지를 재처리한다.
     * 전달 횟수가 {@code maxDelivery} 를 넘으면 DLQ 로 보내고, 그 외에는 회수하여 재처리한다.
     * */
    private void reclaimStuck() {
        PendingMessages pendingMessages = redisTemplate.opsForStream().pending(KEY, GROUP, Range.unbounded(), 100L);
        for (PendingMessage pendingMessage : pendingMessages) {
            if (pendingMessage.getElapsedTimeSinceLastDelivery().toMillis() < reclaimIdleMs) continue;

            RecordId id = pendingMessage.getId();
            if (pendingMessage.getTotalDeliveryCount() > maxDelivery) {
                moveToDlq(id);
            } else {
                reclaimAndProcess(id);
            }
        }
    }

    /**
     * Idle 상태로 멈춘 메시지 소유권을 회수자로 가져와 재처리한다.
     *
     * @param id 회수할 메시지 식별자
     * */
    private void reclaimAndProcess(RecordId id) {
        List<MapRecord<String, Object, Object>> claimed = redisTemplate.opsForStream().claim(
                KEY, GROUP, "reclaimer", Duration.ofMillis(reclaimIdleMs), id);

        claimed.forEach(this::process);
    }

    /**
     * 재전달 한도를 초과한 메시지를 DLQ 스트림으로 옮긴 후 원본은 확인 및 삭제한다.
     * 원본 이력은 FAILED로 확정하며, 확정 실패 시 이동을 미뤄 다음 주기에 재시도한다.
     *
     * @param id DLQ로 보낼 메시지 식별자
     * */
    private void moveToDlq(RecordId id) {
        List<MapRecord<String, Object, Object>> body = redisTemplate.opsForStream()
                .range(KEY, Range.closed(id.getValue(), id.getValue()));

        if (body != null && !body.isEmpty()) {
            MapRecord<String, Object, Object> record = body.get(0);
            Long learnHistoryId = null;

            try {
                learnHistoryId = parseJob(record).learnHistoryId();
            } catch (Exception ex) {
                log.error("[SCORING][QUEUE] DLQ 대상 파싱 불가 id={}", id, ex);
            }

            if (learnHistoryId != null) {
                try {
                    scoringService.fail(learnHistoryId);
                } catch (Exception ex) {
                    log.error("[SCORING][QUEUE] 이력 FAILED 반영 실패 - 다음 주기에 재시도 id={}", id, ex);
                    return;
                }
            }

            redisTemplate.opsForStream().add(DLQ, record.getValue());
        }

        redisTemplate.opsForStream().acknowledge(KEY, GROUP, id);
        redisTemplate.opsForStream().delete(KEY, id);
        log.warn("[SCORING][QUEUE] 재전달 {}회 초과 -> DLQ 이동 id={}", maxDelivery, id);
    }
}
