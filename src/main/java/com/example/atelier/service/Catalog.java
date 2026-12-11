package com.example.atelier.service;

import java.util.*;

public final class Catalog {
  public static final Map<String, String> COLORS;

  static {
    var c = new LinkedHashMap<String, String>();
    c.put("rosewood", "#65000B");
    c.put("hot pink", "#FF46A2");
    c.put("blush", "#fc8eac");
    c.put("bubblegum pink", "#ffc1cc");
    c.put("rosy brown", "#bc8f8f");
    c.put("beige", "#f2e5e1");
    c.put("milky", "#fffcf1");
    c.put("crème", "#f4f4dd");
    c.put("peach", "#ffcba4");
    c.put("tan", "#D2B48C");
    c.put("latte", "#b8844d");
    c.put("brown", "#6e4629");
    c.put("wenge", "#332e2e");
    c.put("black", "#0f0f0f");
    c.put("jean", "#566E90");

    COLORS = Collections.unmodifiableMap(c);
  }

  public static final List<String> PRINTS = List.of("zebra", "leopard", "checked", "polka dot");
  public static final List<String> SIZES = List.of("xxs", "xs", "s", "m", "l", "xl", "xxl");

  private Catalog() {}
}
