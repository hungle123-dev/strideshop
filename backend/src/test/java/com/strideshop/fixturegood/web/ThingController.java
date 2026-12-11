package com.strideshop.fixturegood.web;

import com.strideshop.fixturegood.application.SaveThingService;

public class ThingController {
  private final SaveThingService service;

  public ThingController(SaveThingService service) {
    this.service = service;
  }

  public void post(String name) {
    service.save(name);
  }
}
