package com.strideshop.identity.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.strideshop.identity.domain.model.RawPassword;

class PasswordAdaptersTest {

    private final CommonPasswordsFileAdapter common = new CommonPasswordsFileAdapter();

    @ParameterizedTest
    @ValueSource(strings = {"12345678", "password123", "PassWord123", "matkhau123", "AnhYeuEm"})
    void commonPasswords_areRecognised_whateverTheCase(String password) {
        assertThat(common.contains(new RawPassword(password))).isTrue();
    }

    @Test
    void ordinaryPassword_isNotCommon_andCommentsAreNotPasswords() {
        assertThat(common.contains(new RawPassword("giay chay bo mau den"))).isFalse();
        assertThat(common.contains(new RawPassword("# thường. Chỉ ghi những cái"))).isFalse();
    }

    @Test
    void longestAllowedPassword_canBeHashed_andEachHashHasItsOwnSalt() {
        // cost 4 keeps the test fast; the real cost is checked in RegisterAccountIT
        PasswordHasherAdapter hasher =
                new PasswordHasherAdapter(
                        new DelegatingPasswordEncoder(
                                "bcrypt", Map.of("bcrypt", new BCryptPasswordEncoder(4))));
        RawPassword password = new RawPassword("a".repeat(RawPassword.MAX_BYTES));

        String first = hasher.hash(password);

        assertThat(first).startsWith("{bcrypt}$2").doesNotContain(password.value());
        assertThat(hasher.hash(password)).isNotEqualTo(first);
    }

    @Test
    void matches_onlyTheRightPassword_andUnknownAccountsCostOneCheckToo() {
        AtomicInteger checks = new AtomicInteger();
        BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(4);
        PasswordEncoder counting =
                new PasswordEncoder() {
                    @Override
                    public String encode(CharSequence raw) {
                        return bcrypt.encode(raw);
                    }

                    @Override
                    public boolean matches(CharSequence raw, String encoded) {
                        checks.incrementAndGet();
                        return bcrypt.matches(raw, encoded);
                    }
                };
        PasswordHasherAdapter hasher = new PasswordHasherAdapter(counting);
        RawPassword password = new RawPassword("giay chay bo");
        String hash = hasher.hash(password);

        assertThat(hasher.matches(password, hash)).isTrue();
        assertThat(hasher.matches(new RawPassword("giay chay bp"), hash)).isFalse();
        assertThat(hasher.matches(password, null)).isFalse();
        assertThat(checks).hasValue(3);
    }
}
