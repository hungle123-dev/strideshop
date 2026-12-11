package com.strideshop.fixturedomaintoapp.domain;

import com.strideshop.fixturedomaintoapp.application.port.ThingRepository;

/** Violation: domain depends on the application layer. */
public class Thing {
  public void saveWith(ThingRepository repository) {}
}
