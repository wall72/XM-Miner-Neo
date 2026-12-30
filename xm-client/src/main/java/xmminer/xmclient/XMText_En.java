package xmminer.xmclient;

import java.util.ListResourceBundle;

public class XMText_En extends ListResourceBundle
{
  @Override
  protected Object[][] getContents()
  {
    return new Object[][]{
	{ "about.title", "About" },
	{ "about.ok", "OK" },
	{ "start.failed","XM-Miner could not start its local server." },
	{ "appHome.failed", "cannot prepare app home at %s: %s" },
	{ "appHome.missingResource", "bundled resource not found: %s" },
    };
  }
}
