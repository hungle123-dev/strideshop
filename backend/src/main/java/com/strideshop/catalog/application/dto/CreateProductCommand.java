package com.strideshop.catalog.application.dto;

import java.util.UUID;

import com.strideshop.catalog.domain.model.ProductDetails;

public record CreateProductCommand(UUID adminId, ProductDetails details) {}
