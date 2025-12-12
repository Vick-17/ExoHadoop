package com.tp.profiling;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class CsvParsingTest {

  @Test
  void malformedRecord_detected() {
    String line = "MALFORMED_RECORD_1,Electronics,2025-12-04";
    assertNotEquals(4, line.split(",", -1).length);
  }

  @Test
  void validRecord_has4Fields() {
    String line = "T1001,45.99,Electronics,2025-12-01";
    assertEquals(4, line.split(",", -1).length);
  }
}
