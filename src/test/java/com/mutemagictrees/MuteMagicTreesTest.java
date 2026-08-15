package com.mutemagictrees;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class MuteMagicTreesTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(MuteMagicTreesPlugin.class);
		RuneLite.main(args);
	}
}