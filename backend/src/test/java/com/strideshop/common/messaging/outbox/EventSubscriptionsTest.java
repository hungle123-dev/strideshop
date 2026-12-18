package com.strideshop.common.messaging.outbox;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class EventSubscriptionsTest {

    /**
     * REV-07 A-1: the queue of a retired name is deleted every time the app reaches the broker, so
     * a new consumer must not take that name.
     */
    @Test
    @SuppressWarnings("unchecked")
    void aConsumerWithARetiredName_stopsTheApp() {
        EventConsumer comeback = mock(EventConsumer.class);
        when(comeback.name()).thenReturn(RetiredQueues.CONSUMERS.getFirst());
        ObjectProvider<EventConsumer> consumers = mock(ObjectProvider.class);
        when(consumers.orderedStream()).thenReturn(Stream.of(comeback));

        assertThatThrownBy(() -> new EventSubscriptions(consumers).afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retired");
    }
}
