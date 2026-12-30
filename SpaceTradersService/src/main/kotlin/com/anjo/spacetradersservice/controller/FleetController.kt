package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.configuration.AgentToken
import com.anjo.spacetradersservice.generated.models.ChartShipResponseData
import com.anjo.spacetradersservice.generated.models.Contract
import com.anjo.spacetradersservice.generated.models.Cooldown
import com.anjo.spacetradersservice.generated.models.ExtractResourcesRequest
import com.anjo.spacetradersservice.generated.models.ExtractShipResponseData
import com.anjo.spacetradersservice.generated.models.InstallModuleResponseData
import com.anjo.spacetradersservice.generated.models.InstallMountRequest
import com.anjo.spacetradersservice.generated.models.InstallMountResponseData
import com.anjo.spacetradersservice.generated.models.InstallShipModuleRequest
import com.anjo.spacetradersservice.generated.models.JettisonRequest
import com.anjo.spacetradersservice.generated.models.JumpShipRequest
import com.anjo.spacetradersservice.generated.models.JumpShipResponseData
import com.anjo.spacetradersservice.generated.models.NavShipPatchResponseData
import com.anjo.spacetradersservice.generated.models.NavigateShipRequest
import com.anjo.spacetradersservice.generated.models.NavigateShipResponseData
import com.anjo.spacetradersservice.generated.models.PatchShipNavRequest
import com.anjo.spacetradersservice.generated.models.PurchaseCargoRequest
import com.anjo.spacetradersservice.generated.models.PurchaseShipRequest
import com.anjo.spacetradersservice.generated.models.RefuelShipRequest
import com.anjo.spacetradersservice.generated.models.RefuelShipResponseData
import com.anjo.spacetradersservice.generated.models.RemoveMountRequest
import com.anjo.spacetradersservice.generated.models.RemoveMountResponseData
import com.anjo.spacetradersservice.generated.models.RemoveShipModuleRequest
import com.anjo.spacetradersservice.generated.models.RepairShipResponseData
import com.anjo.spacetradersservice.generated.models.RepairTransaction
import com.anjo.spacetradersservice.generated.models.ScanShipResponseData
import com.anjo.spacetradersservice.generated.models.ScrapShipResponseData
import com.anjo.spacetradersservice.generated.models.ScrapTransaction
import com.anjo.spacetradersservice.generated.models.SellCargoRequest
import com.anjo.spacetradersservice.generated.models.SellShipResponseData
import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.generated.models.ShipCargo
import com.anjo.spacetradersservice.generated.models.ShipModule
import com.anjo.spacetradersservice.generated.models.ShipMount
import com.anjo.spacetradersservice.generated.models.ShipNav
import com.anjo.spacetradersservice.generated.models.ShipPurchaseResponseData
import com.anjo.spacetradersservice.generated.models.ShipRefineRequest
import com.anjo.spacetradersservice.generated.models.ShipRefineResponseData
import com.anjo.spacetradersservice.generated.models.ShipsResponse
import com.anjo.spacetradersservice.generated.models.SiphonShipResponseData
import com.anjo.spacetradersservice.generated.models.SurveyExtractShipResponseData
import com.anjo.spacetradersservice.generated.models.SurveyShipResponseData
import com.anjo.spacetradersservice.generated.models.SystemScanShipResponseData
import com.anjo.spacetradersservice.generated.models.TransferCargoRequest
import com.anjo.spacetradersservice.generated.models.WarpShipResponseData
import com.anjo.spacetradersservice.generated.models.WaypointScanShipResponseData
import com.anjo.spacetradersservice.service.FleetService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/fleet")
class FleetController(
    val fleetService: FleetService,
) {
    @GetMapping
    suspend fun getMyShips(
        @AgentToken token: String,
        @RequestParam(required = false) page: Int = 1,
    ): ShipsResponse = fleetService.getMyShips(page, token)

    @GetMapping("/{shipId}")
    suspend fun getMyShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): Ship = fleetService.getMyShip(shipId, token)

    @PostMapping
    suspend fun purchaseShip(
        @AgentToken token: String,
        @RequestBody request: PurchaseShipRequest,
    ): ShipPurchaseResponseData = fleetService.purchaseShip(request, token)

    @PostMapping("/{shipId}/orbit")
    suspend fun orbitMyShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ShipNav = fleetService.orbitShip(shipId, token)

    @PostMapping("/{shipId}/refine-on-ship")
    suspend fun refineOnShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: ShipRefineRequest,
    ): ShipRefineResponseData = fleetService.refineOnShip(shipId, token, request)

    @PostMapping("/{shipId}/create-chart")
    suspend fun createChart(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ChartShipResponseData = fleetService.createChart(shipId, token)

    @GetMapping("/{shipId}/cooldown")
    suspend fun cooldown(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ResponseEntity<Cooldown> =
        fleetService.getShipCooldown(shipId, token)?.let { ResponseEntity.ok(it) } ?: ResponseEntity.noContent().build()

    @PostMapping("/{shipId}/dock")
    suspend fun dockShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ShipNav = fleetService.dockShip(shipId, token)

    @PostMapping("/{shipId}/create-survey")
    suspend fun createSurvey(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): SurveyShipResponseData = fleetService.createSurvey(shipId, token)

    @PostMapping("/{shipId}/extract-resource")
    suspend fun extractResource(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ExtractShipResponseData = fleetService.extractResource(shipId, token)

    @PostMapping("/{shipId}/extract-gas")
    suspend fun extractGas(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): SiphonShipResponseData = fleetService.extractGasResources(shipId, token)

    @PostMapping("/{shipId}/extract-from-waypoint")
    suspend fun extractFromWaypoint(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: ExtractResourcesRequest,
    ): SurveyExtractShipResponseData = fleetService.extractResourceFromWaypoint(shipId, token, request)

    @PostMapping("/{shipId}/jettison-resources")
    suspend fun throwAwayResources(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: JettisonRequest,
    ): ShipCargo = fleetService.throwAwayResources(shipId, token, request)

    @PostMapping("/{shipId}/jump")
    suspend fun jumpByShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: JumpShipRequest,
    ): JumpShipResponseData = fleetService.jumpByShip(shipId, token, request)

    @PostMapping("/{shipId}/navigate")
    suspend fun navigate(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: NavigateShipRequest,
    ): NavigateShipResponseData = fleetService.navigateShip(shipId, token, request)

    @PatchMapping("/{shipId}/flight-mode")
    suspend fun changeFlightMode(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: PatchShipNavRequest,
    ): NavShipPatchResponseData = fleetService.changeFlightMode(shipId, token, request)

    @GetMapping("/{shipId}/navigation")
    suspend fun getNavigation(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ShipNav = fleetService.getNavShipStatus(shipId, token)

    @PostMapping("/{shipId}/warp")
    suspend fun warpShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: NavigateShipRequest,
    ): WarpShipResponseData = fleetService.warpShip(shipId, token, request)

    @PostMapping("/{shipId}/sell-cargo")
    suspend fun sellCargo(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: SellCargoRequest,
    ): SellShipResponseData = fleetService.sellCargo(shipId, token, request)

    @PostMapping("/{shipId}/scan-system")
    suspend fun scanSystem(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): SystemScanShipResponseData = fleetService.scanSystems(shipId, token)

    @PostMapping("/{shipId}/scan-waypoints")
    suspend fun scanWaypoints(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): WaypointScanShipResponseData = fleetService.scanSystemsWaypoints(shipId, token)

    @PostMapping("/{shipId}/scan-ships")
    suspend fun scanShips(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ScanShipResponseData = fleetService.scanShips(shipId, token)

    @PostMapping("/{shipId}/refuel-ship")
    suspend fun refuelShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: RefuelShipRequest,
    ): RefuelShipResponseData = fleetService.refuelShip(shipId, token, request)

    @PostMapping("/{shipId}/purchase-cargo")
    suspend fun purchaseCargo(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: PurchaseCargoRequest,
    ): SellShipResponseData = fleetService.purchaseCargo(shipId, token, request)

    @PostMapping("/{shipId}/transfer-cargo")
    suspend fun transferCargo(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: TransferCargoRequest,
    ): ShipCargo = fleetService.transferCargo(shipId, token, request)

    @PostMapping("/{shipId}/negotiate-contract")
    suspend fun negotiateContract(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): Contract = fleetService.negotiateContract(shipId, token)

    @GetMapping("/{shipId}/mount")
    suspend fun getShipMounts(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): List<ShipMount> = fleetService.getMounts(shipId, token)

    @PostMapping("/{shipId}/mount")
    suspend fun installMount(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: InstallMountRequest,
    ): InstallMountResponseData = fleetService.installMount(shipId, token, request)

    @DeleteMapping("/{shipId}/mount")
    suspend fun removeMount(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: RemoveMountRequest,
    ): RemoveMountResponseData = fleetService.removeMount(shipId, token, request)

    @GetMapping("/{shipId}/module")
    suspend fun getShipModules(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): List<ShipModule> = fleetService.getModules(shipId, token)

    @PostMapping("/{shipId}/module")
    suspend fun installModule(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: InstallShipModuleRequest,
    ): InstallModuleResponseData = fleetService.installModule(shipId, token, request)

    @DeleteMapping("/{shipId}/module")
    suspend fun removeModule(
        @PathVariable shipId: String,
        @AgentToken token: String,
        @RequestBody request: RemoveShipModuleRequest,
    ): InstallModuleResponseData = fleetService.removeModule(shipId, token, request)

    @GetMapping("/{shipId}/scrap")
    suspend fun getPossibleValueFromScrapShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ScrapTransaction = fleetService.getPossibleValueFromScrapShip(shipId, token)

    @PostMapping("/{shipId}/scrap")
    suspend fun scrapShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): ScrapShipResponseData = fleetService.scrapShip(shipId, token)

    @GetMapping("/{shipId}/repair")
    suspend fun getCostOfRepair(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): RepairTransaction = fleetService.getCostOfRepairShip(shipId, token)

    @PostMapping("/{shipId}/repair")
    suspend fun repairShip(
        @PathVariable shipId: String,
        @AgentToken token: String,
    ): RepairShipResponseData = fleetService.repairShip(shipId, token)
}
