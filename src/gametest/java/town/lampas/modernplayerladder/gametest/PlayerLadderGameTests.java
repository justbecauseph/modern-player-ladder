package town.lampas.modernplayerladder.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import town.lampas.modernplayerladder.command.PlayerLadderCommands;
import town.lampas.modernplayerladder.config.ClickMode;
import town.lampas.modernplayerladder.config.PlayerLadderConfig;
import town.lampas.modernplayerladder.ladder.PlayerLadderEvents;
import town.lampas.modernplayerladder.ladder.PlayerLadderState;

public class PlayerLadderGameTests {
    // The 26.4.1 GameTest helper supplies connected ServerPlayers; Fabric FakePlayer refuses startRiding.
    @SuppressWarnings("removal")
    @GameTest
    public void twoOptedInPlayersCanRideAndDismount(GameTestHelper helper) {
        PlayerLadderConfig previousConfig = PlayerLadderConfig.get();
        ServerPlayer carrier = null;
        ServerPlayer rider = null;

        try {
            PlayerLadderConfig.setInstance(PlayerLadderConfig.createDefault());
            carrier = helper.makeMockServerPlayerInLevel();
            rider = helper.makeMockServerPlayerInLevel();
            carrier.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
            rider.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 2, 2))));

            helper.assertTrue(!carrier.getUUID().equals(rider.getUUID()), "Test players must be distinct");
            helper.assertTrue(carrier.connection != null && rider.connection != null, "Test players must have connections");

            // Consent is required from both players before a mount can start.
            helper.assertTrue(
                PlayerLadderEvents.onUseEntity(rider, helper.getLevel(), InteractionHand.MAIN_HAND, carrier, new EntityHitResult(carrier)) == InteractionResult.PASS,
                "Disabled players must not ride"
            );
            helper.assertTrue(PlayerLadderCommands.executeToggle(rider) == 1, "Rider toggle command failed");
            helper.assertTrue(PlayerLadderState.isEnabled(rider), "Rider was not enabled");
            helper.assertTrue(
                PlayerLadderEvents.onUseEntity(rider, helper.getLevel(), InteractionHand.MAIN_HAND, carrier, new EntityHitResult(carrier)) == InteractionResult.PASS,
                "A disabled carrier must not be mounted"
            );

            helper.assertTrue(PlayerLadderCommands.executeToggle(carrier) == 1, "Carrier toggle command failed");
            helper.assertTrue(PlayerLadderState.isEnabled(carrier), "Carrier was not enabled");
            helper.assertTrue(
                PlayerLadderEvents.onUseEntity(rider, helper.getLevel(), InteractionHand.MAIN_HAND, carrier, new EntityHitResult(carrier)) == InteractionResult.CONSUME,
                "Two opted-in players should mount through the interaction path"
            );
            helper.assertTrue(rider.getVehicle() == carrier, "Rider has the wrong vehicle");
            helper.assertTrue(carrier.getPassengers().contains(rider), "Carrier is missing the rider");

            PlayerLadderCommands.executeToggle(carrier);
            helper.assertTrue(!PlayerLadderState.isEnabled(carrier), "Carrier did not opt out");
            helper.assertTrue(rider.getVehicle() == null, "Carrier opting out did not dismount the rider");
            helper.assertTrue(!carrier.hasPassenger(rider), "Carrier still lists the dismounted rider");

            PlayerLadderCommands.executeToggle(carrier);
            PlayerLadderConfig defaults = PlayerLadderConfig.createDefault();
            PlayerLadderConfig.setInstance(new PlayerLadderConfig(
                ClickMode.PICK_UP,
                defaults.pickUpLimit(),
                defaults.stepUpLimit(),
                defaults.allowLivingEntities(),
                defaults.allowPlayers(),
                defaults.excludedLivingEntities(),
                defaults.rideCommandExtension(),
                defaults.allowInteractions()
            ));
            helper.assertTrue(
                PlayerLadderEvents.onUseEntity(carrier, helper.getLevel(), InteractionHand.MAIN_HAND, rider, new EntityHitResult(rider)) == InteractionResult.CONSUME,
                "Pick-up mode should mount the clicked player on the carrier"
            );
            helper.assertTrue(rider.getVehicle() == carrier, "Pick-up mode gave the rider the wrong vehicle");
            PlayerLadderCommands.executeToggle(rider);
            helper.assertTrue(!PlayerLadderState.isEnabled(rider), "Rider did not opt out");
            helper.assertTrue(rider.getVehicle() == null, "Rider opting out did not dismount");
        } finally {
            if (rider != null) {
                rider.stopRiding();
                helper.getLevel().getServer().getPlayerList().remove(rider);
            }
            if (carrier != null) {
                helper.getLevel().getServer().getPlayerList().remove(carrier);
            }
            PlayerLadderConfig.setInstance(previousConfig);
        }

        helper.succeed();
    }
}
