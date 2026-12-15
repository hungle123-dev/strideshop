package com.strideshop.identity.infrastructure.runner;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.application.dto.CreateFirstStaffCommand;
import com.strideshop.identity.application.port.driving.CreateFirstStaffUseCase;
import com.strideshop.identity.domain.model.RawPassword;
import com.strideshop.identity.infrastructure.config.AuthProperties;

import lombok.RequiredArgsConstructor;

/**
 * Tài khoản nhân viên đầu tiên từ {@code BOOTSTRAP_STAFF_EMAIL}, {@code BOOTSTRAP_STAFF_PASSWORD},
 * {@code BOOTSTRAP_STAFF_ROLE} (M4 plan D-14, M5 plan D-8). Để trống email thì không làm gì; mật
 * khẩu yếu, email sai hay vai trò {@code CUSTOMER} thì app không khởi động.
 */
@Component
@RequiredArgsConstructor
public class FirstStaffRunner implements ApplicationRunner {

    private final AuthProperties properties;
    private final CreateFirstStaffUseCase createFirstStaff;

    @Override
    public void run(ApplicationArguments args) {
        AuthProperties.FirstStaff staff = properties.getFirstStaff();
        if (staff.getEmail().isBlank()) {
            return;
        }
        createFirstStaff.createIfMissing(
                new CreateFirstStaffCommand(
                        new Email(staff.getEmail()),
                        new RawPassword(staff.getPassword()),
                        staff.getRole()));
    }
}
