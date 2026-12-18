package com.mutemagictrees;

import com.google.inject.Guice;
import com.google.inject.testing.fieldbinder.Bind;
import com.google.inject.testing.fieldbinder.BoundFieldModule;
import net.runelite.api.AmbientSoundEffect;
import net.runelite.api.Client;
import net.runelite.api.Deque;
import net.runelite.api.GameState;
import net.runelite.api.WorldView;
import net.runelite.api.events.AmbientSoundEffectCreated;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.client.callback.ClientThread;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.class)
public class MuteMagicTreesPluginUnitTest
{
	private static final int MAGIC_TREE_SOUND = 3134;
	private static final int OTHER_SOUND = 2000;

	@Mock
	@Bind
	private Client client;

	@Mock
	@Bind
	private ClientThread clientThread;

	@Mock
	private WorldView worldView;

	@Inject
	private MuteMagicTreesPlugin plugin;

	private final List<AmbientSoundEffect> sounds = new ArrayList<>();

	@Before
	public void before()
	{
		Guice.createInjector(BoundFieldModule.of(this)).injectMembers(this);

		lenient().when(client.getTopLevelWorldView()).thenReturn(worldView);
		lenient().when(worldView.getAmbientSoundEffects()).thenReturn(new ListDeque(sounds));
		lenient().doAnswer(invocation ->
		{
			((Runnable) invocation.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
	}

	@Test
	public void loggingInRemovesOnlyMagicTreeSounds()
	{
		final AmbientSoundEffect other = sound(OTHER_SOUND);
		sounds.add(sound(MAGIC_TREE_SOUND));
		sounds.add(other);
		sounds.add(sound(MAGIC_TREE_SOUND));

		plugin.onGameStateChanged(gameStateChanged(GameState.LOGGED_IN));

		assertEquals(List.of(other), sounds);
	}

	@Test
	public void otherGameStatesDoNotFilter()
	{
		sounds.add(sound(MAGIC_TREE_SOUND));

		plugin.onGameStateChanged(gameStateChanged(GameState.LOADING));

		assertEquals(1, sounds.size());
	}

	@Test
	public void createdMagicTreeSoundIsRemoved()
	{
		final AmbientSoundEffect magicTree = sound(MAGIC_TREE_SOUND);
		sounds.add(magicTree);

		plugin.onAmbientSoundEffectCreated(new AmbientSoundEffectCreated(worldView, magicTree));

		assertEquals(0, sounds.size());
	}

	@Test
	public void createdOtherSoundDoesNotFilter()
	{
		final AmbientSoundEffect other = sound(OTHER_SOUND);
		sounds.add(other);

		plugin.onAmbientSoundEffectCreated(new AmbientSoundEffectCreated(worldView, other));

		verify(worldView, never()).getAmbientSoundEffects();
	}

	@Test
	public void patchTurningIntoMagicTreeIsRemovedOnNextClientTick()
	{
		// a farming patch's sound starts silent and is switched to the magic tree sound in place
		final AmbientSoundEffect patch = mock(AmbientSoundEffect.class);
		when(patch.getSoundEffectId()).thenReturn(-1);
		sounds.add(patch);

		// the client posts VarbitChanged before it updates the patch's sound, so nothing should be filtered yet
		plugin.onVarbitChanged(new VarbitChanged());
		verify(worldView, never()).getAmbientSoundEffects();

		when(patch.getSoundEffectId()).thenReturn(MAGIC_TREE_SOUND);
		plugin.onClientTick(new ClientTick());

		assertEquals(0, sounds.size());
	}

	@Test
	public void clientTicksWithoutVarbitChangesDoNotFilter()
	{
		plugin.onClientTick(new ClientTick());
		plugin.onClientTick(new ClientTick());

		verify(worldView, never()).getAmbientSoundEffects();
	}

	@Test
	public void varbitChangeFiltersOnlyOnce()
	{
		plugin.onVarbitChanged(new VarbitChanged());
		plugin.onVarbitChanged(new VarbitChanged());
		plugin.onClientTick(new ClientTick());
		plugin.onClientTick(new ClientTick());

		verify(worldView, times(1)).getAmbientSoundEffects();
	}

	@Test
	public void startUpAndShutDownReloadSceneWhenLoggedIn()
	{
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);

		plugin.startUp();
		plugin.shutDown();

		verify(client, times(2)).setGameState(GameState.LOADING);
	}

	@Test
	public void startUpAndShutDownDoNotReloadSceneWhenLoggedOut()
	{
		when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);

		plugin.startUp();
		plugin.shutDown();

		verify(client, never()).setGameState(any(GameState.class));
	}

	private static AmbientSoundEffect sound(final int soundEffectId)
	{
		final AmbientSoundEffect sound = mock(AmbientSoundEffect.class);
		lenient().when(sound.getSoundEffectId()).thenReturn(soundEffectId);
		return sound;
	}

	private static GameStateChanged gameStateChanged(final GameState gameState)
	{
		final GameStateChanged event = new GameStateChanged();
		event.setGameState(gameState);
		return event;
	}

	/**
	 * Minimal client Deque backed by a list, whose iterator supports removal like the real one.
	 */
	private static final class ListDeque implements Deque<AmbientSoundEffect>
	{
		private final List<AmbientSoundEffect> list;

		private ListDeque(final List<AmbientSoundEffect> list)
		{
			this.list = list;
		}

		@Override
		public void addLast(final AmbientSoundEffect value)
		{
			list.add(value);
		}

		@Override
		public void clear()
		{
			list.clear();
		}

		@Override
		public Iterator<AmbientSoundEffect> iterator()
		{
			return list.iterator();
		}
	}
}
