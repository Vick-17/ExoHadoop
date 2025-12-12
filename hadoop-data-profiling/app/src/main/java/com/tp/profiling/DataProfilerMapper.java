package com.tp.profiling;

import java.io.IOException;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Mapper;

public class DataProfilerMapper extends Mapper<LongWritable, Text, Text, Text> {

  private static final Log LOG = LogFactory.getLog(DataProfilerMapper.class);
  private static final Text OUT_KEY = new Text("STATS");

  @Override
  public void map(LongWritable key, Text value, Context context) throws IOException, InterruptedException {
    String line = value.toString().trim();
    if (line.isEmpty()) return;

    if (line.startsWith("TransactionID,Amount,Category,TransactionDate")) {
      context.getCounter(StatsCounters.HEADER_LINE).increment(1);
      LOG.info("SCHEMA_HEADER_DETECTED: " + line);
      LOG.info("SCHEMA_ANALYSIS: 4 champs attendus : [TransactionID (String), Amount (Float), Category (String), TransactionDate (String)]");
      return;
    }

    String[] parts = line.split(",", -1);
    if (parts.length != 4) {
      context.getCounter(StatsCounters.MALFORMED_RECORDS).increment(1);
      LOG.error("MALFORMED_RECORD: Ligne ignorée, " + parts.length + " champs trouvés, 4 attendus. Contenu: " + line);
      return;
    }

    String amountStr = parts[1].trim();
    double amount;
    try {
      amount = Double.parseDouble(amountStr);
    } catch (NumberFormatException e) {
      context.getCounter(StatsCounters.INVALID_AMOUNT_FORMAT).increment(1);
      LOG.error("INVALID_AMOUNT_FORMAT: Amount non numérique. Contenu: " + line);
      return;
    }

    context.getCounter(StatsCounters.VALID_RECORDS).increment(1);
    context.write(OUT_KEY, new Text("VALID|" + amount));
  }
}
