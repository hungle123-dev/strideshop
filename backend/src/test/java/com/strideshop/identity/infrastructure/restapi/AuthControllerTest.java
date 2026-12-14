package com.strideshop.identity.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.dto.RegisterAccountCommand;
import com.strideshop.identity.application.port.driving.RegisterAccountUseCase;
import com.strideshop.identity.domain.exception.EmailTakenException;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.model.RawPassword;
import com.strideshop.identity.infrastructure.restapi.uidto.RegisterRequest;

@WebMvcTest(AuthController.class)
class AuthControllerTest {

    private static final UUID ID = UUID.randomUUID();

    @Autowired MockMvcTester mvc;
    @MockitoBean RegisterAccountUseCase registerAccount;

    @Test
    void register_isCreated_andNeverCached() {
        when(registerAccount.execute(any()))
                .thenReturn(new AccountView(ID, "an@example.com", "CUSTOMER"));

        MvcTestResult result =
                register("{\"email\":\" An@Example.com \",\"password\":\"giay chay bo\"}");

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.id").isEqualTo(ID.toString());
        json.extractingPath("$.data.email").isEqualTo("an@example.com");
        json.extractingPath("$.data.role").isEqualTo("CUSTOMER");
        json.doesNotHavePath("$.data.password");
        json.doesNotHavePath("$.data.passwordHash");
        verify(registerAccount)
                .execute(
                        new RegisterAccountCommand(
                                new Email("an@example.com"), new RawPassword("giay chay bo")));
    }

    @Test
    void roleInTheBody_isIgnored() {
        when(registerAccount.execute(any()))
                .thenReturn(new AccountView(ID, "an@example.com", "CUSTOMER"));

        MvcTestResult result =
                register(
                        "{\"email\":\"an@example.com\",\"password\":\"giay chay"
                                + " bo\",\"role\":\"ADMIN\"}");

        assertThat(result).bodyJson().extractingPath("$.data.role").isEqualTo("CUSTOMER");
    }

    @ParameterizedTest
    @CsvSource({
        "not-an-email, giay chay bo, emailValid",
        "an@example.com, short, passwordValid",
        "'', giay chay bo, email",
        "an@example.com, '', password"
    })
    void invalidField_isNamed_andTheRejectedValueIsNotEchoed(
            String email, String password, String field) throws Exception {
        MvcTestResult result =
                register("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        json.extractingPath("$.errors[0].field").isEqualTo(field);
        if (!password.isEmpty()) {
            assertThat(result.getResponse().getContentAsString()).doesNotContain(password);
        }
        verifyNoInteractions(registerAccount);
    }

    @Test
    void takenEmail_isConflict_commonPassword_isBadRequest() {
        String body = "{\"email\":\"an@example.com\",\"password\":\"giay chay bo\"}";

        when(registerAccount.execute(any())).thenThrow(new EmailTakenException());
        MvcTestResult taken = register(body);
        assertThat(taken).hasStatus(HttpStatus.CONFLICT);
        assertThat(taken).bodyJson().extractingPath("$.code").isEqualTo("EMAIL_TAKEN");

        reset(registerAccount);
        when(registerAccount.execute(any())).thenThrow(new PasswordTooCommonException());
        MvcTestResult common = register(body);
        assertThat(common).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(common).bodyJson().extractingPath("$.code").isEqualTo("PASSWORD_TOO_COMMON");
    }

    @Test
    void requestAndCommand_doNotPrintThePassword() {
        RegisterRequest request = new RegisterRequest("an@example.com", "giay chay bo");

        assertThat(request.toString() + request.toCommand())
                .doesNotContain("giay chay bo")
                .doesNotContain("an@example.com");
    }

    private MvcTestResult register(String body) {
        return mvc.post()
                .uri("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }
}
