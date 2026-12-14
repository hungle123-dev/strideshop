package com.strideshop.identity.application.dto;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.domain.model.RawPassword;

public record RegisterAccountCommand(Email email, RawPassword password) {}
