package com.newspeaking.beapi.modules.scoring.queue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.newspeaking.beapi.config.QueueRedis;
import com.newspeaking.beapi.modules.scoring.config.ScoringQueueProperties;
import com.newspeaking.beapi.modules.scoring.service.ScoringService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class ScoringQueue {

    static final String KEY = "scoring:jobs";
    static final String GROUP = "scoring-workers";
    private static final String FIELD = "job";
    private static final Duration BLOCK = Duration.ofSeconds(2);
    private static final Duration SHUTDOWN_WAIT = Duration.ofSeconds(5);

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final ScoringService scoringService;

    private final int workerCount;
    private final boolean consumerEnabled;

    private volatile boolean running;
    private final List<Thread> threads = new ArrayList<>();
    private final String instanceId = resolveInstanceId();

    public ScoringQueue(
            @QueueRedis StringRedisTemplate stringRedisTemplate,
            ObjectMapper objectMapper,
            ScoringService scoringService,
            ScoringQueueProperties properties
    ) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.scoringService = scoringService;
        this.workerCount = properties.workers();
        this.consumerEnabled = properties.consumerEnabled();
    }

    /**
     * 채점 작업을 스트림에 적재한다.
     *
     * @param job                    오디오 객체 키와 메타데이터를 담은 채점 작업
     * @throws IllegalStateException 직렬화 또는 스트림 적재에 실패한 경우
     * */
    public void enqueue(ScoringJob job) {
        try {
            String json = objectMapper.writeValueAsString(job);
            stringRedisTemplate.opsForStream().add(KEY, Map.of(FIELD, json));
        } catch (Exception ex) {
            throw new IllegalStateException("채점 작업 큐 적재 실패", ex);
        }
    }

    /**
     * 빈 초기화 시 컨슈머 그룹을 보장하고 소비 워커 스레드를 기동한다.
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
            String consumer = "worker-" + instanceId + "-" + i;
            Thread thread = new Thread(() -> consumeLoop(consumer), "scoring-queue-" + consumer);
            thread.setDaemon(true);
            thread.start();
            threads.add(thread);
        }

        log.info("[SCORING][QUEUE] 컨슈머 {}개 시작 instance={} stream={} group={}", workerCount, instanceId, KEY, GROUP);
    }

    /**
     * 빈 소멸 시 소비 루프를 중단하고, 각 스레드가 종료될 때까지 최대 {@code SHUTDOWN_WAIT} 동안 대기한다.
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
            stringRedisTemplate.execute((RedisConnection connection) -> {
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
                List<MapRecord<String, Object, Object>> records = stringRedisTemplate.opsForStream().read(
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
    void process(MapRecord<String, Object, Object> record) {
        try {
            ScoringJob job = parseJob(record);
            scoringService.complete(job);
            stringRedisTemplate.opsForStream().acknowledge(KEY, GROUP, record.getId());
            stringRedisTemplate.opsForStream().delete(KEY, record.getId());
            log.info("[SCORING][QUEUE] 완료 learnHistoryId={} id={}", job.learnHistoryId(), record.getId());
        } catch (Exception ex) {
            log.error("[SCORING][QUEUE] 처리 실패 id={}", record.getId(), ex);
        }
    }

    /**
     * 스트림 메시지의 본문 필드를 {@link ScoringJob} 으로 역직렬화한다.
     *
     * @param record 스트림 메시지
     * @return 역직렬화한 채점 작업
     * @throws Exception 본문 JSON 을 역직렬화하지 못한 경우
     * */
    ScoringJob parseJob(MapRecord<String, Object, Object> record) throws Exception {
        return objectMapper.readValue((String) record.getValue().get(FIELD), ScoringJob.class);
    }

    String instanceId() {
        return instanceId;
    }

    private static String resolveInstanceId() {
        String host = System.getenv("HOSTNAME");
        if (host != null && !host.isBlank()) {
            return host;
        }
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
