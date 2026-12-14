package com.strideshop.identity.infrastructure.adapter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.strideshop.identity.application.port.driven.CommonPasswordsPort;
import com.strideshop.identity.domain.model.RawPassword;

/**
 * Danh sách ở {@code resources/identity/common-passwords.txt}, đọc một lần lúc khởi động. So không
 * phân biệt hoa thường: "Password123" cũng dễ đoán như "password123".
 */
@Component
public class CommonPasswordsFileAdapter implements CommonPasswordsPort {

    private static final String FILE = "identity/common-passwords.txt";

    private final Set<String> passwords;

    public CommonPasswordsFileAdapter() {
        try {
            String text = new ClassPathResource(FILE).getContentAsString(StandardCharsets.UTF_8);
            passwords =
                    text.lines()
                            .map(String::strip)
                            .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                            .map(line -> line.toLowerCase(Locale.ROOT))
                            .collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + FILE, e);
        }
    }

    @Override
    public boolean contains(RawPassword password) {
        return passwords.contains(password.value().toLowerCase(Locale.ROOT));
    }
}
