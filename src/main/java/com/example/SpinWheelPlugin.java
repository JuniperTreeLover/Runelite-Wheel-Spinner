
package com.example;

import com.google.inject.Provides;

import java.awt.event.MouseEvent;

import javax.inject.Inject;
import javax.swing.SwingUtilities;

import net.runelite.client.config.ConfigManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.HotkeyListener;

@PluginDescriptor(
        name = "Spin Wheel",
        description = "A customizable spinning wheel",
        developerPlugin = true
)
public class SpinWheelPlugin extends Plugin
{
    @Inject
    private OverlayManager overlayManager;

    @Inject
    private MouseManager mouseManager;

    @Inject
    private KeyManager keyManager;

    @Inject
    private SpinWheelConfig config;

    @Inject
    private SpinWheelOverlay overlay;

    private boolean wheelVisible = true;

    private final HotkeyListener hotkeyListener =
            new HotkeyListener(() -> config.toggleHotkey())
            {
                @Override
                public void hotkeyPressed()
                {
                    toggleWheel();
                }
            };

    private final MouseAdapter mouseListener = new MouseAdapter()
    {
        @Override
        public MouseEvent mousePressed(MouseEvent event)
        {
            if (wheelVisible
                    && SwingUtilities.isLeftMouseButton(event)
                    && overlay.handleClick(event.getPoint()))
            {
                event.consume();
            }

            return event;
        }
    };

    @Provides
    SpinWheelConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(SpinWheelConfig.class);
    }

    @Override
    protected void startUp()
    {
        wheelVisible = true;

        overlayManager.add(overlay);

        keyManager.registerKeyListener(hotkeyListener);
        mouseManager.registerMouseListener(mouseListener);
    }

    @Override
    protected void shutDown()
    {
        overlayManager.remove(overlay);

        keyManager.unregisterKeyListener(hotkeyListener);
        mouseManager.unregisterMouseListener(mouseListener);

        wheelVisible = false;
    }

    private void toggleWheel()
    {
        wheelVisible = !wheelVisible;

        if (wheelVisible)
        {
            overlayManager.add(overlay);
        }
        else
        {
            overlayManager.remove(overlay);
        }
    }
}
