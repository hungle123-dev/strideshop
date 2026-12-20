package com.strideshop.cart.application.dto;

import java.util.List;
import java.util.UUID;

public record MergeWishlistCommand(UUID accountId, List<String> colorwayCodes) {}
