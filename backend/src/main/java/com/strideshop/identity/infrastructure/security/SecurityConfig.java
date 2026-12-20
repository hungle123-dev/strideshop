package com.strideshop.identity.infrastructure.security;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Người gác cổng: đứng trước mọi controller (AUTH-02, docs/08 §2). <b>Bảng dưới là nơi duy nhất
 * quyết định vai trò nào gọi được URL nào</b>; dữ liệu của ai thì tầng application tự kiểm.
 *
 * <ul>
 *   <li>Mặc định là cấm: API mới quên khai báo ở đây thì phải đăng nhập mới gọi được.
 *   <li>API công khai không cần token, nhưng có gửi token thì token phải đúng: token hết hạn bị trả
 *       401 để client đổi token, không lặng lẽ coi người đang đăng nhập là khách vãng lai.
 *   <li>Không bật CSRF token của Spring: API nhận diện bằng header {@code Authorization}, trang web
 *       khác không tự gắn được. Hai API dùng cookie đăng nhập thì kiểm header {@code Origin}
 *       ({@link AllowedOrigins}).
 *   <li>Response nào không tự đặt {@code Cache-Control} thì Spring Security đặt {@code no-store}:
 *       dữ liệu riêng tư không bị lưu lại vì quên. API muốn được cache phải tự nói ra.
 * </ul>
 */
@Configuration
public class SecurityConfig {

    private static final String SIGN_IN = "/api/v1/auth/";

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, SecurityProblemHandler problems)
            throws Exception {
        http.authorizeHttpRequests(
                urls ->
                        urls.dispatcherTypeMatchers(DispatcherType.ERROR)
                                .permitAll()
                                // cửa hàng: ai cũng xem và mua được
                                .requestMatchers(
                                        HttpMethod.GET,
                                        "/api/v1/products/**",
                                        "/api/v1/categories/**",
                                        "/api/v1/search/**")
                                .permitAll()
                                // HEAD là GET không lấy nội dung: kiểm link, theo dõi còn sống
                                .requestMatchers(
                                        HttpMethod.HEAD,
                                        "/api/v1/products/**",
                                        "/api/v1/categories/**",
                                        "/api/v1/search/**")
                                .permitAll()
                                // trước dòng cart/** ở dưới: luật khớp đầu tiên thắng
                                .requestMatchers("/api/v1/cart/merge")
                                .authenticated()
                                .requestMatchers(
                                        "/api/v1/cart/**", "/api/v1/checkout/**", SIGN_IN + "**")
                                .permitAll()
                                // tra cứu đơn bằng mã + email (ORD-13): chỉ xem, đã che
                                .requestMatchers(HttpMethod.POST, "/api/v1/orders/lookup")
                                .permitAll()
                                // Stripe gọi vào: tự kiểm chữ ký riêng (ORD-06)
                                .requestMatchers("/api/v1/webhooks/**")
                                .permitAll()
                                // vận hành và tài liệu API. Số đo (prometheus) không có dữ liệu của
                                // khách, nhưng không dành cho internet: nginx không chuyển
                                // /actuator
                                .requestMatchers(
                                        "/actuator/health/**",
                                        "/actuator/info",
                                        "/actuator/prometheus",
                                        "/v3/api-docs/**",
                                        "/swagger-ui.html",
                                        "/swagger-ui/**")
                                .permitAll()
                                // nhân viên
                                .requestMatchers("/api/v1/admin/orders/**")
                                .hasAnyRole("STAFF", "ADMIN")
                                .requestMatchers("/api/v1/admin/**")
                                .hasRole("ADMIN")
                                .anyRequest()
                                .authenticated());
        http.oauth2ResourceServer(
                tokens ->
                        tokens.bearerTokenResolver(ignoringSignInUrls())
                                .authenticationEntryPoint(problems)
                                .accessDeniedHandler(problems)
                                .jwt(jwt -> jwt.jwtAuthenticationConverter(rolesFromClaim())));
        http.exceptionHandling(
                e -> e.authenticationEntryPoint(problems).accessDeniedHandler(problems));
        return http.csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    /**
     * Đăng nhập, đổi token, đăng xuất không dùng access token. Client lỡ gửi kèm cái đã hết hạn thì
     * bỏ qua, nếu không thì đúng lúc cần đổi token lại bị chặn.
     */
    private static BearerTokenResolver ignoringSignInUrls() {
        DefaultBearerTokenResolver header = new DefaultBearerTokenResolver();
        return request ->
                request.getRequestURI().startsWith(SIGN_IN) ? null : header.resolve(request);
    }

    private static JwtAuthenticationConverter rolesFromClaim() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(JwtAccessTokenAdapter.ROLES_CLAIM);
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }
}
