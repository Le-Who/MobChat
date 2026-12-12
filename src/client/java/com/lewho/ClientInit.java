// SPDX-FileCopyrightText: 2025 lewho LLC
// SPDX-License-Identifier: GPL-3.0-or-later
// Assets CC-BY-NC-SA-4.0; CreatureChat™ trademark © lewho LLC - unauthorized use prohibited
package com.lewho;

import com.lewho.network.ClientPackets;
import com.lewho.particle.CreatureParticleFactory;
import com.lewho.particle.LeadParticleFactory;
import com.lewho.particle.Particles;
import com.lewho.ui.BubbleRenderer;
import com.lewho.ui.ClickHandler;
import com.lewho.ui.InventoryKeyHandler;
import com.lewho.ui.PlayerMessageManager;
import com.lewho.update.ClientUpdateManager;
import com.lewho.utils.TickDelta;
import com.lewho.inventory.ModMenus;
import com.lewho.inventory.MobInventoryScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.gui.screens.MenuScreens;

public class ClientInit implements ClientModInitializer {
    private static long tickCounter = 0;

    @Override
    public void onInitializeClient() {
        ParticleFactoryRegistry.getInstance().register(Particles.HEART_SMALL_PARTICLE,   CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.HEART_BIG_PARTICLE,     CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.FIRE_SMALL_PARTICLE,    CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.FIRE_BIG_PARTICLE,      CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.ATTACK_PARTICLE,        CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.FLEE_PARTICLE,          CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.FOLLOW_FRIEND_PARTICLE, CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.FOLLOW_ENEMY_PARTICLE,  CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.PROTECT_PARTICLE,       CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.LEAD_FRIEND_PARTICLE,   CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.LEAD_ENEMY_PARTICLE,    CreatureParticleFactory::new);
        ParticleFactoryRegistry.getInstance().register(Particles.LEAD_PARTICLE,          LeadParticleFactory::new);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            tickCounter++;
            PlayerMessageManager.tickUpdate();
            ClientUpdateManager.tick(client);
        });

        ClickHandler.register();
        InventoryKeyHandler.register();
        ClientPackets.register();
        MenuScreens.register(ModMenus.MOB_INVENTORY, MobInventoryScreen::new);

        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(ctx -> {
            float delta = TickDelta.get(ctx);
            BubbleRenderer.drawTextAboveEntities(ctx, tickCounter, delta);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            BubbleRenderer.reset();
            ClientPackets.reset();
        });
    }
}
