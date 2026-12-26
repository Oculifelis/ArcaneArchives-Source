package com.aranaira.arcanearchives.client;

import com.aranaira.arcanearchives.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ManifestOptionsScreen extends ScaledScreen {
    private final Screen parent;
    public ManifestOptionsScreen(Screen parent){super(ArchiveText.of("screen.options"),228,296);this.parent=parent;}
    @Override protected void init(){
        int x=canvasWidth()/2-110,y=canvasHeight()/2-144;
        addRenderableWidget(Button.builder(label("option.remember_search",ClientPreferences.persistSearch),b->{ClientPreferences.persistSearch=!ClientPreferences.persistSearch;b.setMessage(label("option.remember_search",ClientPreferences.persistSearch));ClientPreferences.save();}).bounds(x,y,220,20).build());
        addRenderableWidget(Button.builder(label("option.close_unless_shift",ClientPreferences.closeWithoutShift),b->{ClientPreferences.closeWithoutShift=!ClientPreferences.closeWithoutShift;b.setMessage(label("option.close_unless_shift",ClientPreferences.closeWithoutShift));ClientPreferences.save();}).bounds(x,y+24,220,20).build());
        addRenderableWidget(Button.builder(label("screen.sync_jei",ClientPreferences.syncJei),b->{ClientPreferences.syncJei=!ClientPreferences.syncJei;b.setMessage(label("screen.sync_jei",ClientPreferences.syncJei));ClientPreferences.save();}).bounds(x,y+48,220,20).build());
        addRenderableWidget(Button.builder(ArchiveText.of("option.tracking_distance",ClientPreferences.trackingDistance),b->{ClientPreferences.trackingDistance=ClientPreferences.trackingDistance>=300?50:ClientPreferences.trackingDistance+50;b.setMessage(ArchiveText.of("option.tracking_distance",ClientPreferences.trackingDistance));ClientPreferences.save();}).bounds(x,y+72,220,20).build());
        addRenderableWidget(Button.builder(label("option.hud",ClientPreferences.showHud),b->{ClientPreferences.showHud=!ClientPreferences.showHud;b.setMessage(label("option.hud",ClientPreferences.showHud));ClientPreferences.save();}).bounds(x,y+96,220,20).build());
        addRenderableWidget(Button.builder(label("option.colourblind",ClientPreferences.colourblind),b->{ClientPreferences.colourblind=!ClientPreferences.colourblind;b.setMessage(label("option.colourblind",ClientPreferences.colourblind));ClientPreferences.save();}).bounds(x,y+120,220,20).build());
        addRenderableWidget(Button.builder(label("option.ornate",ClientPreferences.prettyGuis),b->{ClientPreferences.prettyGuis=!ClientPreferences.prettyGuis;b.setMessage(label("option.ornate",ClientPreferences.prettyGuis));ClientPreferences.save();}).bounds(x,y+144,220,20).build());
        addRenderableWidget(Button.builder(label("option.borders",ClientPreferences.manifestGrid),b->{ClientPreferences.manifestGrid=!ClientPreferences.manifestGrid;b.setMessage(label("option.borders",ClientPreferences.manifestGrid));ClientPreferences.save();}).bounds(x,y+168,220,20).build());
        if(parent instanceof LegacyScreens.Manifest screen)addRenderableWidget(Button.builder(ArchiveText.of(screen.getMenu().mode==0?"option.clicks_track":"option.clicks_take"),b->{int mode=screen.getMenu().mode; minecraft.gameMode.handleInventoryButtonClick(screen.getMenu().containerId,3);b.setMessage(ArchiveText.of(mode==0?"option.clicks_take":"option.clicks_track"));}).bounds(x,y+192,220,20).build());
        addRenderableWidget(Button.builder(label("option.chests_known_only",ClientPreferences.defaultNoNew),b->{ClientPreferences.defaultNoNew=!ClientPreferences.defaultNoNew;b.setMessage(label("option.chests_known_only",ClientPreferences.defaultNoNew));ClientPreferences.save();ClientPreferences.sync();}).bounds(x,y+216,220,20).build());
        addRenderableWidget(Button.builder(label("option.trove_gives_one",ClientPreferences.trovesDispense),b->{ClientPreferences.trovesDispense=!ClientPreferences.trovesDispense;b.setMessage(label("option.trove_gives_one",ClientPreferences.trovesDispense));ClientPreferences.save();ClientPreferences.sync();}).bounds(x,y+240,220,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose()).bounds(x,y+268,220,20).build());
    }
    private static Component label(String text,boolean value){return net.minecraft.network.chat.CommonComponents.optionStatus(ArchiveText.of(text),value);}
    @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g,int mouseX,int mouseY,float partial){beginCanvas(g);super.extractRenderState(g,canvasX(mouseX),canvasY(mouseY),partial);endCanvas(g);}
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
