package com.strideshop.identity.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.strideshop.identity.domain.model.RawPassword;

/**
 * Requests run on virtual threads, which share as many real threads as there are CPU cores and are
 * never preempted. If hashing ran on them, a burst of sign-ups would occupy every core's thread and
 * no other request could continue, not even to give its database connection back.
 */
class PasswordHashingStarvationTest {

    @Test
    void whileEverybodyIsHashing_otherRequestsStillRun() throws Exception {
        AtomicBoolean burning = new AtomicBoolean();
        AtomicBoolean otherRequestRan = new AtomicBoolean();
        long giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        // "hashing" that burns CPU until another virtual thread gets a turn (or the test gives up)
        PasswordEncoder busy =
                new PasswordEncoder() {
                    @Override
                    public String encode(CharSequence raw) {
                        while (burning.get()
                                && !otherRequestRan.get()
                                && System.nanoTime() < giveUp) {
                            Thread.onSpinWait();
                        }
                        return "{busy}hash";
                    }

                    @Override
                    public boolean matches(CharSequence raw, String encoded) {
                        throw new UnsupportedOperationException();
                    }
                };
        try (PasswordHasherAdapter hasher = new PasswordHasherAdapter(busy)) {
            burning.set(true); // the adapter hashed once for itself while being built
            int signUps = 4 * Runtime.getRuntime().availableProcessors();
            CountDownLatch started = new CountDownLatch(1);
            List<Thread> people = new ArrayList<>();
            for (int i = 0; i < signUps; i++) {
                people.add(
                        Thread.ofVirtual()
                                .start(
                                        () -> {
                                            started.countDown();
                                            hasher.hash(new RawPassword("giay chay bo"));
                                        }));
            }
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            Thread.sleep(200); // let the sign-ups take every thread they can get

            Thread other = Thread.ofVirtual().start(() -> otherRequestRan.set(true));

            assertThat(other.join(java.time.Duration.ofSeconds(2))).isTrue();
            for (Thread person : people) {
                person.join();
            }
        }
    }
}
