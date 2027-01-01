package com.anjo.spacetraders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.center
import androidx.compose.ui.tooling.preview.Preview
import com.anjo.spacetraders.presentation.BotDialog
import com.anjo.spacetraders.presentation.EarnedNote
import com.anjo.spacetraders.presentation.FleetSection
import com.anjo.spacetraders.presentation.GoodsSection
import com.anjo.spacetraders.presentation.JumpDialog
import com.anjo.spacetraders.presentation.NavigationTag
import com.anjo.spacetraders.presentation.NextStepSection
import com.anjo.spacetraders.presentation.ServiceDialog
import com.anjo.spacetraders.presentation.ServiceOffer
import com.anjo.spacetraders.ui.Accent
import com.anjo.spacetraders.ui.ActionRow
import com.anjo.spacetraders.ui.Callout
import com.anjo.spacetraders.ui.Choice
import com.anjo.spacetraders.ui.ChoiceChip
import com.anjo.spacetraders.ui.ChoiceDialog
import com.anjo.spacetraders.ui.ConfirmDialog
import com.anjo.spacetraders.ui.Fact
import com.anjo.spacetraders.ui.Hologram
import com.anjo.spacetraders.ui.ItemRow
import com.anjo.spacetraders.ui.LanguageMenu
import com.anjo.spacetraders.ui.Loadable
import com.anjo.spacetraders.ui.LoadableContent
import com.anjo.spacetraders.ui.MapCamera
import com.anjo.spacetraders.ui.MapNode
import com.anjo.spacetraders.ui.MessageState
import com.anjo.spacetraders.ui.Meter
import com.anjo.spacetraders.ui.Note
import com.anjo.spacetraders.ui.PlaceStage
import com.anjo.spacetraders.ui.ProgressBar
import com.anjo.spacetraders.ui.RainbowStripe
import com.anjo.spacetraders.ui.RainbowText
import com.anjo.spacetraders.ui.ScreenList
import com.anjo.spacetraders.ui.Section
import com.anjo.spacetraders.ui.ShipStage
import com.anjo.spacetraders.ui.SpaceBackdrop
import com.anjo.spacetraders.ui.SpaceMap
import com.anjo.spacetraders.ui.SpaceTradersTheme
import com.anjo.spacetraders.ui.Spacecraft
import com.anjo.spacetraders.ui.Spacing
import com.anjo.spacetraders.ui.StatusDot
import com.anjo.spacetraders.ui.StatusTag
import com.anjo.spacetraders.ui.SymbolDialog
import com.anjo.spacetraders.ui.SystemMap
import com.anjo.spacetraders.ui.UnitsDialog

@Composable
private fun PreviewPart(content: @Composable () -> Unit) =
    SpaceTradersTheme { SpaceBackdrop { Column(Modifier.padding(Spacing.medium), Arrangement.spacedBy(Spacing.medium)) { content() } } }

@Preview
@Composable
fun SectionPreview() =
    PreviewPart {
        Section("Cargo") {
            Fact("Flight mode", "Cruise")
            Meter("Fuel", 320, 400, Accent.orange)
            ProgressBar(0.6f, Accent.green)
            StatusDot(Accent.blue)
            StatusTag("In orbit", Accent.green)
            Note("The hold is almost full.")
            ItemRow("Iron ore", "60 units", leading = { StatusDot(Accent.yellow) }) { Text("58") }
            ActionRow { Button({}) { Text("Sell cargo") } }
            NavigationTag(Samples.flyingShip.nav, Samples.clock)
            EarnedNote(3_200)
        }
    }

@Preview
@Composable
fun ChipPreview() =
    PreviewPart {
        ActionRow {
            ChoiceChip("Cruise", isSelected = true) {}
            ChoiceChip("Burn", isSelected = false) {}
        }
    }

@Preview
@Composable
fun BrandPreview() =
    PreviewPart {
        RainbowStripe()
        RainbowText("Space Traders", MaterialTheme.typography.displaySmall)
        LanguageMenu()
    }

@Preview
@Composable
fun ListPreview() = PreviewPart { ScreenList(fleet, { it.symbol }, { Note("Three ships") }) { Section(it.symbol) { Note("Ready") } } }

@Preview
@Composable
fun MessagePreview() = PreviewPart { MessageState("No ships", "Buy a ship at a shipyard.", "Open shipyards") }

@Preview
@Composable
fun LoadingPreview() = PreviewPart { LoadableContent<Unit>(Loadable.Loading, {}) {} }

@Preview
@Composable
fun FailedPreview() = PreviewPart { LoadableContent<Unit>(Loadable.Failed("No connection to the server"), {}) {} }

@Preview
@Composable
fun ShipStagePreview() = PreviewPart { ShipStage(Samples.flyingShip, Samples.clock) }

@Preview
@Composable
fun PlaceStagePreview() = PreviewPart { PlaceStage(Samples.waypoint, listOf(Samples.dockedShip)) }

@Preview
@Composable
fun HologramPreview() = PreviewPart { ActionRow { Spacecraft.entries.forEach { Hologram(it, Accent.blue, it.name) } } }

@Preview
@Composable
fun SpaceMapPreview() =
    PreviewPart {
        SpaceMap(remember { MapCamera() }) { size ->
            MapNode({ size.center }, "Planet H50", selected = true, {}, {})
            Callout({ size.center }, size) { Text("Planet H50") }
        }
    }

@Preview
@Composable
fun SystemMapPreview() =
    PreviewPart {
        SystemMap(Samples.system, mapOf(Samples.waypoint.symbol to Samples.waypoint), fleet, null, { true }, {}, Samples.clock)
    }

@Preview
@Composable
fun NextStepPreview() = PreviewPart { NextStepSection(command, commandModel, NoNavigation, Samples.clock) }

@Preview
@Composable
fun FleetSectionPreview() =
    PreviewPart {
        FleetSection(command, NoNavigation, Samples.clock)
        GoodsSection(command, NoNavigation)
    }

@Preview
@Composable
fun ConfirmDialogPreview() = PreviewPart { ConfirmDialog("Scrap the ship?", "The ship is gone for good.", "Scrap ship", {}, {}) }

@Preview
@Composable
fun UnitsDialogPreview() = PreviewPart { UnitsDialog("Sell iron ore", 60, "Sell", {}, ", 58 credits each") {} }

@Preview
@Composable
fun ChoiceDialogPreview() =
    PreviewPart { ChoiceDialog("Choose a good", listOf(Choice("IRON", "Iron", "210 credits")), "Nothing to choose", {}, {}) }

@Preview
@Composable
fun SymbolDialogPreview() = PreviewPart { SymbolDialog("Open a system", "System symbol", "Open system", {}, {}) }

@Preview
@Composable
fun BotDialogPreview() = PreviewPart { BotDialog(Samples.ship, {}, {}) }

@Preview
@Composable
fun ServiceDialogPreview() = PreviewPart { ServiceDialog("ORION-1", ServiceOffer(isScrap = false, 1_200), shipModel) }

@Preview
@Composable
fun JumpDialogPreview() = PreviewPart { JumpDialog(listOf("X1-ZZ9-A1"), {}, {}) }
