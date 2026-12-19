package com.strideshop.common.messaging.outbox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import com.strideshop.common.domain.event.DomainEvent;

import lombok.RequiredArgsConstructor;

/**
 * Ai nhận sự kiện nào. Dựng một lần khi app khởi động, sau khi mọi bean đã tạo xong: bên nhận gọi
 * use case, use case có thể phát sự kiện, nên nối sớm hơn thì các bean chờ nhau thành vòng.
 */
@Component
@RequiredArgsConstructor
public class EventSubscriptions implements SmartInitializingSingleton {

    /**
     * Một bên nhận của một loại sự kiện.
     *
     * @param outsideDatabase xem {@link EventConsumer#worksOutsideDatabase}
     */
    record Subscription(String consumer, Consumer<DomainEvent> handler, boolean outsideDatabase) {}

    private final ObjectProvider<EventConsumer> consumers;
    private final Map<String, Class<? extends DomainEvent>> types = new HashMap<>();
    private final Map<String, List<Subscription>> subscriptions = new HashMap<>();
    private String registering;
    private boolean registeringOutsideDatabase;

    @Override
    public void afterSingletonsInstantiated() {
        consumers
                .orderedStream()
                .forEach(
                        consumer -> {
                            registering = consumer.name();
                            registeringOutsideDatabase = consumer.worksOutsideDatabase();
                            // Queue của tên đã bỏ bị xóa mỗi lần nối broker (RetiredQueues).
                            if (RetiredQueues.CONSUMERS.contains(registering)) {
                                throw new IllegalStateException(
                                        "Consumer name " + registering + " is retired");
                            }
                            consumer.subscribe(this);
                        });
    }

    /** Gọi từ {@link EventConsumer#subscribe}. */
    public <E extends DomainEvent> void event(Class<E> type, Consumer<E> handler) {
        String name = type.getSimpleName();
        Class<?> known = types.putIfAbsent(name, type);
        List<Subscription> existing = subscriptions.computeIfAbsent(name, n -> new ArrayList<>());
        // Tên loại và tên bên nhận nằm trong DB: trùng thì sự kiện sẽ giao nhầm hoặc bị bỏ qua.
        if ((known != null && known != type)
                || existing.stream().anyMatch(s -> s.consumer().equals(registering))) {
            throw new IllegalStateException(
                    "Duplicate subscription: %s by %s".formatted(type.getName(), registering));
        }
        existing.add(
                new Subscription(
                        registering,
                        event -> handler.accept(type.cast(event)),
                        registeringOutsideDatabase));
    }

    boolean wants(DomainEvent event) {
        return subscriptions.containsKey(event.eventType());
    }

    /**
     * @throws IllegalStateException khi không còn ai nhận loại này, ví dụ vừa rollback về bản cũ.
     *     Coi là lỗi để sự kiện ở lại chờ, không bị đánh dấu xong.
     */
    Class<? extends DomainEvent> typeOf(String eventType) {
        Class<? extends DomainEvent> type = types.get(eventType);
        if (type == null) {
            throw new IllegalStateException("No consumer for event type " + eventType);
        }
        return type;
    }

    /**
     * @throws IllegalStateException khi bên này không còn nhận loại này: bản cũ để lại binding trên
     *     broker. Coi là lỗi để tin vào queue lỗi cho người xem, không lặng lẽ biến mất.
     */
    Subscription of(String consumer, String eventType) {
        return subscriptions.getOrDefault(eventType, List.of()).stream()
                .filter(s -> s.consumer().equals(consumer))
                .findFirst()
                .orElseThrow(
                        () -> new IllegalStateException(consumer + " does not take " + eventType));
    }

    /** Mỗi bên nhận cần queue với những loại sự kiện nào ({@link EventTopology}). */
    Map<String, List<String>> eventTypesByConsumer() {
        Map<String, List<String>> result = new TreeMap<>();
        subscriptions.forEach(
                (type, all) ->
                        all.forEach(
                                s ->
                                        result.computeIfAbsent(s.consumer(), c -> new ArrayList<>())
                                                .add(type)));
        return result;
    }
}
