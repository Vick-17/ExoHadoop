package com.tp.profiling;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;

import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Reducer;

public class DataProfilerReducer extends Reducer<Text, Text, Text, Text> {

  private final Text outKey = new Text();
  private final Text outVal = new Text();

  @Override
  public void reduce(Text key, Iterable<Text> values, Context context) throws IOException, InterruptedException {
    long totalRecords = 0;
    BigDecimal totalAmount = BigDecimal.ZERO;

    for (Text t : values) {
      String s = t.toString();
      if (!s.startsWith("VALID|")) continue;

      String amountStr = s.substring("VALID|".length());
      try {
        BigDecimal a = new BigDecimal(amountStr);
        totalAmount = totalAmount.add(a);
        totalRecords++;
      } catch (NumberFormatException ignored) {

      }
    }

    totalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);

    outKey.set("TOTAL_AMOUNT");
    outVal.set(totalAmount.toPlainString());
    context.write(outKey, outVal);

    outKey.set("TOTAL_RECORDS");
    outVal.set(Long.toString(totalRecords));
    context.write(outKey, outVal);
  }
}
