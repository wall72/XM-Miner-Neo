package xmminer.xmclient;

import java.util.ListResourceBundle;

public class XMText_En extends ListResourceBundle
{
  @Override
  protected Object[][] getContents()
  {
    return new Object[][]{
	{ "node.fileExtract", "File Extract" },
	{ "node.dbExtract", "DB Extract" },
	{ "node.sampling", "Sampling" },
	{ "node.partitioning", "Partitioning" },
	{ "node.calculate", "Calculate" },
	{ "node.columnSelect", "Column Select" },
	{ "node.dataQuery", "Data Query" },
	{ "node.regression", "Regression" },
	{ "node.association", "Association" },
	{ "node.sequence", "Sequence" },
	{ "node.c45", "C45" },
	{ "node.neuralNetwork", "NN" },
	{ "node.data", "Data" },
	{ "about.title","About" },
	{ "about.ok", "OK" },
	{ "start.failed","XM-Miner could not start its local server." },
	{ "appHome.failed", "cannot prepare app home at %s: %s" },
	{ "appHome.missingResource", "bundled resource not found: %s" },
    };
  }
}
