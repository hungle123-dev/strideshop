package com.strideshop.customer.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.customer.application.dto.AddAddressCommand;
import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.dto.AddressView;
import com.strideshop.customer.application.dto.EditAddressCommand;
import com.strideshop.customer.application.dto.RemoveAddressCommand;
import com.strideshop.customer.application.port.driving.AddAddressUseCase;
import com.strideshop.customer.application.port.driving.AddressBookQueryUseCase;
import com.strideshop.customer.application.port.driving.EditAddressUseCase;
import com.strideshop.customer.application.port.driving.RemoveAddressUseCase;
import com.strideshop.customer.domain.exception.AddressBookFullException;
import com.strideshop.customer.domain.model.AddressDetails;

@WebMvcTest(AddressBookController.class)
class AddressBookControllerTest {

    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID ADDRESS = UUID.randomUUID();
    private static final Principal CALLER = ACCOUNT::toString;
    private static final String BODY =
            """
            {"fullName":"An","phone":"+84 90 123 4567","line1":"1 Le Loi","ward":"Phuong 1","province":"HCM"%s}
            """;

    @Autowired MockMvcTester mvc;
    @MockitoBean AddressBookQueryUseCase query;
    @MockitoBean AddAddressUseCase add;
    @MockitoBean EditAddressUseCase edit;
    @MockitoBean RemoveAddressUseCase remove;

    @Test
    void get_returnsTheCallersBook_neverCached() {
        when(query.get(ACCOUNT)).thenReturn(book());

        var result = mvc.get().uri("/api/v1/me/addresses").principal(CALLER).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.data.maxAddresses").isEqualTo(10);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.data.addresses[0].isDefault")
                .isEqualTo(true);
        assertThat(result).bodyJson().extractingPath("$.data.addresses[0].line2").isEqualTo("");
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void add_is201_andPassesTheDetailsNormalised() {
        when(add.execute(any())).thenReturn(book());

        assertThat(
                        mvc.post()
                                .uri("/api/v1/me/addresses")
                                .principal(CALLER)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(BODY.formatted(",\"makeDefault\":true")))
                .hasStatus(HttpStatus.CREATED);
        verify(add)
                .execute(
                        new AddAddressCommand(
                                ACCOUNT,
                                new AddressDetails(
                                        "An", "0901234567", "1 Le Loi", "", "Phuong 1", "", "HCM"),
                                true));
    }

    @Test
    void edit_withoutMakeDefault_meansFalse() {
        when(edit.execute(any())).thenReturn(book());

        assertThat(
                        mvc.put()
                                .uri("/api/v1/me/addresses/" + ADDRESS)
                                .principal(CALLER)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(BODY.formatted("")))
                .hasStatusOk();
        verify(edit)
                .execute(
                        new EditAddressCommand(
                                ACCOUNT,
                                ADDRESS,
                                new AddressDetails(
                                        "An", "0901234567", "1 Le Loi", "", "Phuong 1", "", "HCM"),
                                false));
    }

    @Test
    void remove_passesTheCallerAndTheAddress() {
        when(remove.execute(any())).thenReturn(AddressBookView.empty());

        assertThat(mvc.delete().uri("/api/v1/me/addresses/" + ADDRESS).principal(CALLER))
                .hasStatusOk();
        verify(remove).execute(new RemoveAddressCommand(ACCOUNT, ADDRESS));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"phone\":\"0901234567\",\"line1\":\"x\",\"ward\":\"Phuong"
                        + " 1\",\"province\":\"HCM\"}",
                "{\"fullName\":\"An\",\"phone\":\"12345\",\"line1\":\"x\",\"ward\":\"Phuong"
                        + " 1\",\"province\":\"HCM\"}",
                "{\"fullName\":\"An\",\"phone\":\"0901234567\",\"line1\":\"x\"}",
                "{\"fullName\":\"An\",\"phone\":\"0901234567\",\"line1\":\"x\",\"ward\":\"Phuong"
                        + " 1\",\"province\":\"HCM\",\"ward\":\"%s\"}"
            })
    void invalidAddress_is400_andReachesNoUseCase(String body) {
        assertThat(
                        mvc.post()
                                .uri("/api/v1/me/addresses")
                                .principal(CALLER)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body.formatted("w".repeat(101))))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("VALIDATION_FAILED");
        verifyNoInteractions(add);
    }

    @Test
    void fullBook_is409_withItsCode() {
        when(add.execute(any())).thenThrow(new AddressBookFullException(10));

        assertThat(
                        mvc.post()
                                .uri("/api/v1/me/addresses")
                                .principal(CALLER)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(BODY.formatted("")))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("ADDRESS_BOOK_FULL");
    }

    private static AddressBookView book() {
        return new AddressBookView(
                List.of(
                        new AddressView(
                                ADDRESS, "An", "0901234567", "1 Le Loi", "", "", "", "HCM", true)),
                10);
    }
}
