package com.strideshop.fixturewebtodomain.web;

import com.strideshop.fixturewebtodomain.domain.Thing;

/** Violation: web returns a domain object instead of a response DTO (docs/14 §2). */
public class ThingController {
  public Thing get() {
    return new Thing("x");
  }
}
