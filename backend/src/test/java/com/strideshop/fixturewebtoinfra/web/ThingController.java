package com.strideshop.fixturewebtoinfra.web;

import com.strideshop.fixturewebtoinfra.infrastructure.ThingJpaEntity;

/** Violation: web depends on infrastructure. */
public class ThingController {
  public ThingJpaEntity get() {
    return new ThingJpaEntity();
  }
}
