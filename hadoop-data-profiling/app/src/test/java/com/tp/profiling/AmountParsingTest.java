package com.tp.profiling;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AmountParsingTest {

  @Test
  void parseAmount_ok() {
    assertDoesNotThrow(() -> Double.parseDouble("45.99"));
  }

  @Test
  void parseAmount_ko() {
    assertThrows(NumberFormatException.class, () -> Double.parseDouble("NOT_A_NUMBER"));
  }
}
