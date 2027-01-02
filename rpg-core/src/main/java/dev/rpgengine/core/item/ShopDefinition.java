package dev.rpgengine.core.item;

import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * What a shop sells.
 *
 * @param stock ids of the items for sale
 */
@Builder
public record ShopDefinition(String id, List<String> stock) {

  public ShopDefinition {
    stock = stock == null ? Collections.emptyList() : List.copyOf(stock);
  }
}
