package com.strideshop.identity.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.application.dto.AccessTokenView;
import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.dto.RegisterAccountCommand;
import com.strideshop.identity.application.dto.ResetPasswordCommand;
import com.strideshop.identity.application.dto.SignedInView;
import com.strideshop.identity.application.port.driving.ForgotPasswordUseCase;
import com.strideshop.identity.application.port.driving.LoginUseCase;
import com.strideshop.identity.application.port.driving.LogoutUseCase;
import com.strideshop.identity.application.port.driving.RefreshSessionUseCase;
import com.strideshop.identity.application.port.driving.RegisterAccountUseCase;
import com.strideshop.identity.application.port.driving.ResetPasswordUseCase;
import com.strideshop.identity.domain.exception.EmailTakenException;
import com.strideshop.identity.domain.exception.InvalidCredentialsException;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.exception.RefreshRacedException;
import com.strideshop.identity.domain.exception.ResetTokenInvalidException;
import com.strideshop.identity.domain.exception.SessionEndedException;
import com.strideshop.identity.domain.model.RawPassword;
import com.strideshop.identity.infrastructure.config.AuthProperties;
import com.strideshop.identity.infrastructure.restapi.uidto.RegisterRequest;
import com.strideshop.identity.infrastructure.restapi.uidto.ResetPasswordRequest;
import com.strideshop.identity.infrastructure.security.AllowedOrigins;

@WebMvcTest(AuthController.class)
@Import({SessionCookies.class, AllowedOrigins.class, AuthControllerTest.Config.class})
class AuthControllerTest {

    private static final UUID ID = UUID.randomUUID();

    @Autowired MockMvcTester mvc;
    @MockitoBean RegisterAccountUseCase registerAccount;
    @MockitoBean LoginUseCase login;
    @MockitoBean RefreshSessionUseCase refreshSession;
    @MockitoBean LogoutUseCase logout;
    @MockitoBean ForgotPasswordUseCase forgotPassword;
    @MockitoBean ResetPasswordUseCase resetPassword;

    @TestConfiguration
    @EnableConfigurationProperties(AuthProperties.class)
    static class Config {}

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

    @Test
    void login_putsTheRefreshTokenOnlyInAStrictHttpOnlyCookie() throws Exception {
        when(login.login(any())).thenReturn(signedIn());

        MvcTestResult result =
                post("login", "{\"email\":\"an@example.com\",\"password\":\"giay chay bo\"}");

        assertThat(result).hasStatusOk();
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        List<String> cookies = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(cookies).hasSize(2);
        assertThat(cookies.get(0))
                .startsWith("refresh_token=r1;")
                // no profile here: Secure is the default (review M4 R-2)
                .contains(
                        "HttpOnly",
                        "SameSite=Strict",
                        "Path=/api/v1/auth",
                        "Max-Age=604800",
                        "Secure");
        // the web page reads this one (D-5): it says "there is a session" and nothing else
        assertThat(cookies.get(1))
                .startsWith("signed_in=1;")
                .contains("SameSite=Strict", "Path=/;", "Max-Age=604800", "Secure")
                .doesNotContain("HttpOnly");
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.accessToken").isEqualTo("jwt");
        json.extractingPath("$.data.expiresIn").isEqualTo(900);
        json.extractingPath("$.data.account.email").isEqualTo("an@example.com");
        assertThat(result.getResponse().getContentAsString()).doesNotContain("r1");
    }

    @Test
    void wrongCredentials_are401() {
        when(login.login(any())).thenThrow(new InvalidCredentialsException());

        MvcTestResult result =
                post("login", "{\"email\":\"an@example.com\",\"password\":\"giay chay bo\"}");

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CREDENTIALS");
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void endedSession_clearsTheCookie_butARaceKeepsIt() {
        when(refreshSession.refresh("old")).thenThrow(new SessionEndedException());
        when(refreshSession.refresh("raced")).thenThrow(new RefreshRacedException());

        MvcTestResult ended = refresh("old", null);
        MvcTestResult raced = refresh("raced", null);

        assertThat(ended).hasStatus(HttpStatus.UNAUTHORIZED);
        assertBothCookiesCleared(ended);
        assertThat(raced).hasStatus(HttpStatus.CONFLICT);
        assertThat(raced).bodyJson().extractingPath("$.code").isEqualTo("REFRESH_RACED");
        // by now the browser holds the other tab's new cookie: clearing it would sign An out
        assertThat(raced.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void cookieEndpoints_refuseOtherWebsites() {
        when(refreshSession.refresh("r1")).thenReturn(signedIn());

        for (String origin :
                new String[] {"https://evil.example", "null", "http://localhost:30001"}) {
            MvcTestResult refused = refresh("r1", origin);
            assertThat(refused).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(refused).bodyJson().extractingPath("$.code").isEqualTo("ORIGIN_NOT_ALLOWED");
        }
        assertThat(
                        mvc.post()
                                .uri("/api/v1/auth/logout")
                                .cookie(new Cookie("refresh_token", "r1"))
                                .header(HttpHeaders.ORIGIN, "https://evil.example"))
                .hasStatus(HttpStatus.FORBIDDEN);
        verifyNoInteractions(refreshSession, logout);

        assertThat(refresh("r1", "http://localhost:3000")).hasStatusOk(); // the shop
    }

    @Test
    void logout_endsTheSession_andClearsTheCookie_signedInOrNot() {
        MvcTestResult result =
                mvc.post()
                        .uri("/api/v1/auth/logout")
                        .cookie(new Cookie("refresh_token", "r1"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        assertBothCookiesCleared(result);
        verify(logout).logout("r1");
        assertThat(mvc.post().uri("/api/v1/auth/logout")).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void forgot_isAlwaysAccepted_withNothingInTheBody() {
        MvcTestResult result = post("password/forgot", "{\"email\":\" An@Example.com \"}");

        assertThat(result).hasStatus(HttpStatus.ACCEPTED);
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(result.getResponse().getContentLength()).isZero();
        verify(forgotPassword).requestReset(new Email("an@example.com"));
    }

    @Test
    void forgot_badEmail_isNamed() {
        MvcTestResult result = post("password/forgot", "{\"email\":\"not-an-email\"}");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("emailValid");
        verifyNoInteractions(forgotPassword);
    }

    @Test
    void reset_changesThePassword_andClearsTheCookies() {
        MvcTestResult result =
                post("password/reset", "{\"token\":\"t1\",\"password\":\"giay chay bo moi\"}");

        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        assertBothCookiesCleared(result);
        verify(resetPassword)
                .reset(new ResetPasswordCommand("t1", new RawPassword("giay chay bo moi")));
    }

    @ParameterizedTest
    @CsvSource({"t1, short, passwordValid", "'', giay chay bo moi, token", "t1, '', password"})
    void reset_invalidField_isNamed_andTheRejectedValueIsNotEchoed(
            String token, String password, String field) throws Exception {
        MvcTestResult result =
                post(
                        "password/reset",
                        "{\"token\":\"" + token + "\",\"password\":\"" + password + "\"}");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        json.extractingPath("$.errors[0].field").isEqualTo(field);
        if (!password.isEmpty()) {
            assertThat(result.getResponse().getContentAsString()).doesNotContain(password);
        }
        verifyNoInteractions(resetPassword);
    }

    @Test
    void reset_deadLink_isBadRequest_andKeepsTheCookies() {
        org.mockito.Mockito.doThrow(new ResetTokenInvalidException())
                .when(resetPassword)
                .reset(any());

        MvcTestResult result =
                post("password/reset", "{\"token\":\"t1\",\"password\":\"giay chay bo moi\"}");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("RESET_TOKEN_INVALID");
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void resetRequest_printsNeitherTokenNorPassword() {
        ResetPasswordRequest request = new ResetPasswordRequest("t1-secret", "giay chay bo moi");

        assertThat(request.toString() + request.toCommand())
                .doesNotContain("t1-secret")
                .doesNotContain("giay chay bo moi");
    }

    private static void assertBothCookiesCleared(MvcTestResult result) {
        List<String> cookies = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(cookies).hasSize(2);
        assertThat(cookies.get(0))
                .startsWith("refresh_token=;")
                .contains("Max-Age=0", "Path=/api/v1/auth");
        assertThat(cookies.get(1)).startsWith("signed_in=;").contains("Max-Age=0", "Path=/;");
    }

    private static SignedInView signedIn() {
        return new SignedInView(
                new AccessTokenView("jwt", Duration.ofMinutes(15)),
                "r1",
                new AccountView(ID, "an@example.com", "CUSTOMER"));
    }

    private MvcTestResult refresh(String token, String origin) {
        var request =
                mvc.post().uri("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", token));
        return (origin == null ? request : request.header(HttpHeaders.ORIGIN, origin)).exchange();
    }

    private MvcTestResult post(String action, String body) {
        return mvc.post()
                .uri("/api/v1/auth/" + action)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }
}
