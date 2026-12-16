package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.ChangeColorwayImagesCommand;

public interface ChangeColorwayImagesUseCase {

    AdminProductView execute(ChangeColorwayImagesCommand command);
}
