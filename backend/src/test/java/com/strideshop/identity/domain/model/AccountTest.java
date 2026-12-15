package com.strideshop.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.strideshop.common.domain.model.Email;

class AccountTest {

    private static final Email EMAIL = new Email("an@example.com");

    @Test
    void selfRegistered_isAlwaysACustomer() {
        Account account = Account.registerCustomer(EMAIL, "{bcrypt}hash");

        assertThat(account.getId()).isNotNull();
        assertThat(account.getEmail()).isEqualTo(EMAIL);
        assertThat(account.getPasswordHash()).isEqualTo("{bcrypt}hash");
        assertThat(account.getRole()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void everyPartIsRequired() {
        assertThatThrownBy(() -> Account.registerCustomer(null, "{bcrypt}hash"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Account.registerCustomer(EMAIL, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void changePassword_keepsEverythingElse() {
        Account account = Account.registerCustomer(EMAIL, "{bcrypt}old");

        account.changePassword("{bcrypt}new");

        assertThat(account.getPasswordHash()).isEqualTo("{bcrypt}new");
        assertThat(account.getEmail()).isEqualTo(EMAIL);
        assertThat(account.getRole()).isEqualTo(Role.CUSTOMER);
        assertThatThrownBy(() -> account.changePassword(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(account.getPasswordHash()).isEqualTo("{bcrypt}new");
    }
}
