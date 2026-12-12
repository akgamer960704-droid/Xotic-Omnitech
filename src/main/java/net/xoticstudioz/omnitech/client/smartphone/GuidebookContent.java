package net.xoticstudioz.omnitech.client.smartphone;

import java.util.List;

/**
 * Built-in fallback Guidebook chapters mirroring the Patchouli xotic_guidebook datapack.
 * Strictly documents ONLY current Xotic Omnitech Beta v0.1 features.
 */
public final class GuidebookContent {
    public record Chapter(String title, String subtitle, List<String> paragraphs) {}

    public static final List<Chapter> CHAPTERS = List.of(
            new Chapter(
                    "1. Getting Started & Xotic Accounts",
                    "Shared Multi-Account System & Crafting",
                    List.of(
                            "Xotic Accounts are shared globally across both Xotic Smartphones and Xotic Desktop Computers. Anyone who knows a username and password can sign in; passwords are always masked with '*' and stored hashed.",
                            "Obtain a Xotic Smartphone from any Wandering Trader (guaranteed offer: 64 Emeralds + 1,000 XZ Coins with an equipped ATM Card) or order one through XoticBay.",
                            "Craft the Xotic Desktop Computer (Iron, Redstone, Glass Panes, Ender Pearl, Comparator) and The Remote (Gold, Copper, Ender Pearl, Iron) on any Crafting Table."
                    )
            ),
            new Chapter(
                    "2. XZ Coins, ATM Cards & Banking",
                    "Earnings, Curios Slot, Loans & Village Security",
                    List.of(
                            "Earn XZ Coins automatically from day one (no card required to earn): +5 Neutral Mob, +20 Passive Mob, +50 Hostile Mob, +1,000 Boss Mob, and +1 per 100% naturally grown mature crop (bonemeal or modded growth boosts pay 0).",
                            "Find a minimal windowless ATM Kiosk in any Overworld village to create your single ATM Card (atm_card(<PlayerName>)). Equip it in the Curios [ATM Card] slot to spend coins and unlock the ATM Item Exchange; hold it in hand & right-click a player for Gift & Loan contracts.",
                            "Loans support auto-deduction and optional Strict Default Enforcement (death + all slots locked except Hotbar Slot 1 until debt + penalty is earned). Breaking an ATM requires a Diamond Pickaxe+ and deploys 2 obsidian-breaking Enforcer Iron Golems (2x HP/ATK/DEF, teleport pursuit, 0 drops) while permanently banning you from trading in that village only."
                    )
            ),
            new Chapter(
                    "3. Server Container Shop (Creative)",
                    "Global World Catalog Configuration",
                    List.of(
                            "The Server Container Shop block is restricted to Creative Mode and manages one global world catalog shared across every ATM Machine, Computer, and Smartphone automatically.",
                            "Configure Buy listings (Xotic Omnitech or Server Market, Drone or Helicopter delivery), ATM Sell payouts, and Computer-exclusive Creature Marketplace listings.",
                            "Use the built-in registry search picker for any vanilla or modded item/mob, or drag items directly from JEI when JEI is installed."
                    )
            ),
            new Chapter(
                    "4. Xotic Smartphone & All 28 Apps",
                    "Navigation, 3D Camera, Gallery, GPS & XHub",
                    List.of(
                            "Press Esc to close the phone while saving your active app for instant resume. Press Shift + Backspace to go Back one step (and to exit 3D Camera back into the GUI). Hold the phone in your Off-Hand to activate Torch Pro's rear dynamic flashlight.",
                            "The fixed 5-icon bottom dock holds Camera, GPS, Settings (Center), XHub, and XoticBay, with 3 customizable home slots above it and a Slide-Up App Drawer with live search.",
                            "Camera launches a full-screen 3D spyglass viewfinder (Photo, Video, Panorama, Selfie Fun Mode). Gallery supports local disk import (config/xotic_omnitech/gallery/<account>/). GPS provides 2D/3D terrain mapping, waypoints & portal math. XHub installs 12 downloadable apps including XoticBank, XChat, Nexus Mobile (5-block cap), XTrade, Mob Dex, Bounty Tracker, XMusic (up to 10 local .mp3), Craft Companion, XPlay, XoticVault, CCTV Viewer (5-cam cap) & BuildCalc. For Beta v0.1 testing, use the temporary Recharge 100% button in Settings."
                    )
            ),
            new Chapter(
                    "5. Xotic Computer, Live CRT & Nexus Connect",
                    "Power Lifecycle, 20-Block Cap, The Remote & JEI",
                    List.of(
                            "Computers start switched off (dark glass chassis). Right-click to power on and log into your Xotic Account. Closing with Esc leaves the Computer awake and projects a live in-world CRT preview of your last screen right onto the monitor block without opening the GUI. Select Start -> Shut Down to turn off the screen and require login again.",
                            "Dual-Mode Nexus Connect supports up to 20 connected blocks per account: (1) Virtual Machine UI Slot hosts & ticks self-contained BlockItems inside the hidden chunk-loaded nexus_chamber dimension; (2) The Remote (Shift+Right-Click block -> Right-Click Computer) links externally wired or multiblock machines.",
                            "Opened Nexus block GUIs appear inside a draggable, closable OS window within the ~94% ceramic CRT bezel. If JEI is installed, the optional JEI side app appears automatically for recipe browsing and side-by-side crafting with Nexus GUIs."
                    )
            ),
            new Chapter(
                    "6. Drone & Helicopter Deliveries & Mob DNA",
                    "Open-Sky Orders, Winch Chains & Apex Extraction",
                    List.of(
                            "XoticBay and Creature Marketplace orders require the Overworld and an unobstructed open sky at the target coordinates. Vehicles approach visibly from the horizon over 5 minutes (6,000 ticks) and persist safely across chunk unloads.",
                            "Small orders arrive via 4-rotor Delivery Drone in a tamper-proof passcode package (unlock with your Xotic Account password). Heavy Item Containers and Apex Creature Cages arrive via Heavy-Lift Helicopter hovering at build height (Y = 316) using 3D steel winch chains.",
                            "Item Containers place BlockItems directly on the ground (collect with Diamond Pickaxe+). Creature Cages release 2x HP/strength hyper-hostile Apex mobs with a 10-second spawn stun, no block breaking, and no drops. Reaching 0 HP triggers a 30-second knockout with spinning golden stars: right-click with Glass Bottles to extract universal vanilla/modded Mob DNA Bottles (despawns at 15 bottles or timeout; hard cap 16)."
                    )
            )
    );

    private GuidebookContent() {}
}
