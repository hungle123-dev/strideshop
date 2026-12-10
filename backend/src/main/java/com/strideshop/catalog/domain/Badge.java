package com.strideshop.catalog.domain;

/**
 * Marketing label on a product card. {@link #NEW} is derived from the release date (FR-CAT-07); the
 * others are assigned by an admin.
 */
public enum Badge {
  NEW,
  BEST_SELLER,
  AWARD_WINNING,
  BEST_SELLING_GIFT,
  TRENDING
}
