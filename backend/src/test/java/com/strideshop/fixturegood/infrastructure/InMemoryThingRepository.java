package com.strideshop.fixturegood.infrastructure;

import com.strideshop.fixturegood.application.port.ThingRepository;
import com.strideshop.fixturegood.domain.Thing;
import java.util.ArrayList;
import java.util.List;

public class InMemoryThingRepository implements ThingRepository {
  private final List<Thing> things = new ArrayList<>();

  @Override
  public void save(Thing thing) {
    things.add(thing);
  }
}
