package com.strideshop.identity.application.dto;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.domain.model.RawPassword;
import com.strideshop.identity.domain.model.Role;

/** Tài khoản nhân viên đầu tiên từ cấu hình (M4 plan D-14, M5 plan D-8). */
public record CreateFirstStaffCommand(Email email, RawPassword password, Role role) {}
