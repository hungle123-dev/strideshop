package com.strideshop.fixturegood.application;

import com.strideshop.fixturegood.application.port.ThingRepository;
import com.strideshop.fixturegood.domain.Thing;

public class SaveThingService {
  private final ThingRepository repository;

  public SaveThingService(ThingRepository repository) {
    this.repository = repository;
  }

  public void save(String name) {
    repository.save(new Thing(name));
  }
}
