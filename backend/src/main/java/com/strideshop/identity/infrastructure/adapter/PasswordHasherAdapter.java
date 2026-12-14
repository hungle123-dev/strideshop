package com.strideshop.identity.infrastructure.adapter;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.domain.model.RawPassword;

/**
 * Băm mật khẩu trên một nhóm thread thật riêng, không trên virtual thread của request.
 *
 * <p>Virtual thread chia nhau số thread thật bằng số nhân CPU và không bị ép nhường. Băm ăn trọn
 * CPU hàng trăm ms, nên vài chục người đăng ký cùng lúc sẽ chiếm hết: request khác đã có kết quả từ
 * DB mà không được chạy tiếp, cứ giữ kết nối, và cả app hết kết nối theo. Ở nhóm riêng, hệ điều
 * hành chia CPU cho mọi bên; request đang chờ băm chỉ nằm chờ, không chiếm gì.
 *
 * <p>Nhóm dùng nửa số nhân: đông người đăng ký thì họ xếp hàng, phần còn lại của shop vẫn chạy.
 */
@Component
public class PasswordHasherAdapter implements PasswordHasherPort, AutoCloseable {

    private final PasswordEncoder encoder;
    private final ExecutorService hashing;

    /** Bản băm không của ai, để kiểm cho đủ thời gian khi email không có tài khoản. */
    private final String hashOfNobody;

    public PasswordHasherAdapter(PasswordEncoder encoder) {
        this.encoder = encoder;
        this.hashing =
                Executors.newFixedThreadPool(
                        Math.max(1, Runtime.getRuntime().availableProcessors() / 2),
                        Thread.ofPlatform().name("password-hashing-", 0).daemon().factory());
        this.hashOfNobody = encoder.encode(SecretTokens.newToken());
    }

    @Override
    public String hash(RawPassword password) {
        return compute(() -> encoder.encode(password.value()));
    }

    @Override
    public boolean matches(RawPassword password, String hash) {
        boolean matches =
                compute(
                        () ->
                                encoder.matches(
                                        password.value(), hash == null ? hashOfNobody : hash));
        return matches && hash != null;
    }

    private <T> T compute(Supplier<T> work) {
        return CompletableFuture.supplyAsync(work, hashing).join();
    }

    /** Spring gọi khi app tắt. */
    @Override
    public void close() {
        hashing.close();
    }
}
