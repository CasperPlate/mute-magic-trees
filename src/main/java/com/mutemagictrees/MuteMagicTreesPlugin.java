package com.mutemagictrees;

import net.runelite.api.AmbientSoundEffect;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.WorldView;
import net.runelite.api.events.AmbientSoundEffectCreated;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.SoundEffectID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

import javax.inject.Inject;
import java.util.Iterator;

@PluginDescriptor(
	name = "Mute Magic Trees",
	description = "Mutes Magic Tree ambient sound effects while allowing all other ambient sounds to continue playing",
	tags = {"sound", "magic tree", "ambient"}
)
public class MuteMagicTreesPlugin extends Plugin
{
	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;

	// The ambient sound of ObjectID.MAGICTREE.
	// Magic trees grown in farming tree patches (e.g. ObjectID.MAGIC_TREE_FULLYGROWN_1) use this same sound.
	private static final int MAGIC_TREE_AMBIENT_SOUND_ID = SoundEffectID.MAGIC_TREE_LOOP;

	// Set when a varbit changes, since that can turn a tree patch into a magic tree with an ambient sound
	private boolean ambientSoundsChanged;

	@Override
	protected void startUp()
	{
		// reload the scene to remove magic tree ambient sounds
		reloadScene();
	}

	@Override
	protected void shutDown()
	{
		// reload the scene to reapply magic tree ambient sounds
		reloadScene();
	}

	@Subscribe
	public void onGameStateChanged(final GameStateChanged gameStateChanged)
	{
		if (gameStateChanged.getGameState() == GameState.LOGGED_IN)
		{
			filterMagicTreeAmbientSound(client.getTopLevelWorldView());
		}
	}

	@Subscribe
	public void onVarbitChanged(final VarbitChanged varbitChanged)
	{
		// Farming patches are multilocs: their existing ambient sound is updated in place when the patch varbit
		// changes, without an AmbientSoundEffectCreated event. The client applies that update after this event
		// is posted, so filter on the next client tick instead (which is still before the sound starts playing).
		ambientSoundsChanged = true;
	}

	@Subscribe
	public void onClientTick(final ClientTick clientTick)
	{
		if (ambientSoundsChanged)
		{
			ambientSoundsChanged = false;
			filterMagicTreeAmbientSound(client.getTopLevelWorldView());
		}
	}

	@Subscribe
	public void onAmbientSoundEffectCreated(final AmbientSoundEffectCreated ambientSoundEffectCreated)
	{
		// a magic tree growing back after being chopped adds its sound again after the scene has loaded
		if (ambientSoundEffectCreated.getAmbientSoundEffect().getSoundEffectId() == MAGIC_TREE_AMBIENT_SOUND_ID)
		{
			filterMagicTreeAmbientSound(ambientSoundEffectCreated.getWorldView());
		}
	}

	private void reloadScene()
	{
		clientThread.invoke(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				client.setGameState(GameState.LOADING);
			}
		});
	}

	private void filterMagicTreeAmbientSound(final WorldView worldView)
	{
		final Iterator<AmbientSoundEffect> iterator = worldView.getAmbientSoundEffects().iterator();

		while (iterator.hasNext())
		{
			if (iterator.next().getSoundEffectId() == MAGIC_TREE_AMBIENT_SOUND_ID)
			{
				iterator.remove();
			}
		}
	}
}
