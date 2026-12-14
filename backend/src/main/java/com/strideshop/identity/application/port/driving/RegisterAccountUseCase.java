package com.strideshop.identity.application.port.driving;

import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.dto.RegisterAccountCommand;

public interface RegisterAccountUseCase {

    AccountView execute(RegisterAccountCommand command);
}
