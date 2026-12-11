package com.strideshop.fixturegood.application.port;

import com.strideshop.fixturegood.domain.Thing;

public interface ThingRepository {
  void save(Thing thing);
}
