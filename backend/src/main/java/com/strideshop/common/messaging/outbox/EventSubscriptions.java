package com.strideshop.common.messaging.outbox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    /** Một bên nhận của một loại sự kiện. */
    record Subscription(String consumer, Consumer<DomainEvent> handler) {}

    private final ObjectProvider<EventConsumer> consumers;
    private final Map<String, Class<? extends DomainEvent>> types = new HashMap<>();
    private final Map<String, List<Subscription>> subscriptions = new HashMap<>();
    private String registering;

    @Override
    public void afterSingletonsInstantiated() {
        consumers
                .orderedStream()
                .forEach(
                        consumer -> {
                            registering = consumer.name();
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
        existing.add(new Subscription(registering, event -> handler.accept(type.cast(event))));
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

    List<Subscription> of(String eventType) {
        return subscriptions.getOrDefault(eventType, List.of());
    }
}
