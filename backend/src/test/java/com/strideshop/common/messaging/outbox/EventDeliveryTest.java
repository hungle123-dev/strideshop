package com.strideshop.common.messaging.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.PlatformTransactionManager;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.messaging.outbox.EventSubscriptions.Subscription;
import com.strideshop.support.ProbeEvents.ProbeEvent;

/**
 * REV-07 A-2, NOTI-01: a consumer whose work is outside the database (an email) runs with no
 * transaction around it, and is marked done only once the work is done. Database consumers are
 * covered end to end in {@link OutboxIT}.
 */
class EventDeliveryTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");

    private final OutboxStore store = mock(OutboxStore.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final EventDelivery delivery =
            new EventDelivery(store, Clock.fixed(NOW, ZoneOffset.UTC), transactions);
    private final List<DomainEvent> done = new ArrayList<>();
    private final ProbeEvent event = ProbeEvent.of("order placed");

    @Test
    void outsideTheDatabase_noTransaction_markedAfterTheWork() {
        when(store.isProcessed("mail", event.eventId())).thenReturn(false);
        Subscription mail =
                new Subscription(
                        "mail",
                        e -> {
                            verify(store, never()).markProcessed(any(), any(), any());
                            done.add(e);
                        },
                        true);

        delivery.deliver(mail, event);

        assertThat(done).containsExactly(event);
        verify(store).markProcessed("mail", event.eventId(), NOW);
        verifyNoInteractions(transactions);
    }

    @Test
    void outsideTheDatabase_alreadyDone_notDoneAgain() {
        when(store.isProcessed("mail", event.eventId())).thenReturn(true);

        delivery.deliver(new Subscription("mail", done::add, true), event);

        assertThat(done).isEmpty();
        verify(store, never()).markProcessed(any(), any(), any());
    }

    /** Not marked: the event comes back, as for any failed consumer. */
    @Test
    void outsideTheDatabase_workFails_notMarked() {
        Subscription broken =
                new Subscription(
                        "mail",
                        e -> {
                            throw new IllegalStateException("SMTP down");
                        },
                        true);

        assertThatThrownBy(() -> delivery.deliver(broken, event)).hasMessage("SMTP down");
        verify(store, never()).markProcessed(any(), any(), any());
    }

    @Test
    void inTheDatabase_markedFirst_insideOneTransaction() {
        when(store.markProcessed(eq("sales"), eq(event.eventId()), any())).thenReturn(true);

        delivery.deliver(new Subscription("sales", done::add, false), event);

        assertThat(done).containsExactly(event);
        InOrder order = inOrder(transactions, store);
        order.verify(transactions).getTransaction(any());
        order.verify(store).markProcessed("sales", event.eventId(), NOW);
        order.verify(transactions).commit(any());
        verify(store, never()).isProcessed(any(), any());
    }
}
