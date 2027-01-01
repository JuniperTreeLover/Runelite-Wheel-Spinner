
package com.example;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;

@ConfigGroup("spinwheel")
public interface SpinWheelConfig extends Config
{
    @ConfigItem(
            keyName = "wheelEntries",
            name = "Wheel entries",
            description = "Names separated by commas",
            position = 0
    )
    default String wheelEntries()
    {
        return "Zulrah, Vorkath, Nex, Chambers, ToA, Nightmare";
    }

    @ConfigItem(
            keyName = "wheelPrompt",
            name = "Wheel title",
            description = "Text displayed above the wheel",
            position = 1
    )
    default String wheelPrompt()
    {
        return "SPIN THE WHEEL";
    }

    @ConfigItem(
            keyName = "toggleHotkey",
            name = "Toggle wheel hotkey",
            description = "Keyboard shortcut to show or hide the wheel",
            position = 2
    )
    default Keybind toggleHotkey()
    {
        return new Keybind(
                KeyEvent.VK_W,
                InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK
        );
    }

    @Range(min = 75, max = 150)
    @ConfigItem(
            keyName = "wheelSize",
            name = "Wheel size",
            description = "Adjust wheel size from 75% to 150%",
            position = 3
    )
    default int wheelSize()
    {
        return 100;
    }

    @Range(min = 2, max = 15)
    @ConfigItem(
            keyName = "spinDuration",
            name = "Spin duration",
            description = "How long each spin lasts in seconds",
            position = 4
    )
    default int spinDuration()
    {
        return 5;
    }

    @Range(min = 1, max = 20)
    @ConfigItem(
            keyName = "winnersPerRound",
            name = "Winners per round",
            description = "Number of unique winners to select",
            position = 5
    )
    default int winnersPerRound()
    {
        return 1;
    }

    @ConfigItem(
            keyName = "eliminateWinner",
            name = "Remove winner after spin",
            description = "Permanently remove winners from the configured list",
            position = 6
    )
    default boolean eliminateWinner()
    {
        return false;
    }

    @Range(min = 0, max = 100000)
    @ConfigItem(
            keyName = "spinSoundId",
            name = "Spin sound ID",
            description = "OSRS sound effect ID played when spinning. 0 disables it",
            position = 7
    )
    default int spinSoundId()
    {
        return 0;
    }

    @Range(min = 0, max = 100000)
    @ConfigItem(
            keyName = "winnerSoundId",
            name = "Winner sound ID",
            description = "OSRS sound effect ID played when a winner is selected. 0 disables it",
            position = 8
    )
    default int winnerSoundId()
    {
        return 0;
    }

    @Range(min = 0, max = 100000)
    @ConfigItem(
            keyName = "tickSoundId",
            name = "Tick sound ID",
            description = "OSRS sound effect ID played as segments pass the pointer. 0 disables it",
            position = 9
    )
    default int tickSoundId()
    {
        return 0;
    }
}
