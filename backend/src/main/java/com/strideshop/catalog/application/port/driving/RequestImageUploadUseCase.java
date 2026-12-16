package com.strideshop.catalog.application.port.driving;

import com.strideshop.catalog.application.dto.ImageUploadView;
import com.strideshop.catalog.application.dto.RequestImageUploadCommand;

public interface RequestImageUploadUseCase {

    ImageUploadView execute(RequestImageUploadCommand command);
}
