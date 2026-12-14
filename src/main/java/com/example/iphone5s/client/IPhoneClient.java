package com.example.iphone5s.client;

import com.example.iphone5s.IPhoneMod;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;

public class IPhoneClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        IPhoneMod.openPhone = () -> MinecraftClient.getInstance().setScreen(new PhoneScreen());
    }
}
