package co.xenastudios.xmoney.hookconsumer;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Never released. {@code /hooktest} charges and pays a player through Vault's {@link Economy},
 * found in Bukkit's services the way Paper plugins find it, and logs {@code HOOK TEST PASS} or
 * what failed: proof that a Paper plugin with an optional, class-sharing Vault dependency sees
 * Vault, and an economy, when xMoney stands in for Vault.
 */
@SuppressWarnings("deprecation")
public final class HookConsumer extends JavaPlugin {

    @Override
    public void onEnable() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
            event.registrar().register("hooktest", "Charges and pays through Vault's API.", new BasicCommand() {
                @Override
                public void execute(CommandSourceStack source, String[] args) {
                    run();
                }
            }));
    }

    private void run() {
        List<String> failures = new ArrayList<>();
        if (!Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            failures.add("Vault isn't seen as installed");
        }
        RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);
        Economy economy = registration == null ? null : registration.getProvider();
        if (economy == null) {
            failures.add("no economy is ready");
            getLogger().info("HOOK TEST FAIL: " + String.join("; ", failures));
            return;
        }
        OfflinePlayer player = Bukkit.getOfflinePlayer(UUID.fromString("00000000-0000-4000-8000-00000000beef"));
        double start = economy.getBalance(player);
        if (!economy.depositPlayer(player, 25).transactionSuccess()) {
            failures.add("give failed");
        }
        if (!economy.has(player, start + 20)) {
            failures.add("has is false after give");
        }
        if (!economy.withdrawPlayer(player, 20).transactionSuccess()) {
            failures.add("take failed");
        }
        if (economy.has(player, 1_000_000) || economy.withdrawPlayer(player, 1_000_000).transactionSuccess()) {
            failures.add("took more than the balance");
        }
        if (Math.abs(economy.getBalance(player) - (start + 5)) > 1e-9) {
            failures.add("balance is " + economy.getBalance(player));
        }
        String shown = economy.format(5);
        if (!"$5.00".equals(shown)) {
            failures.add("format gave " + shown);
        }
        getLogger().info(failures.isEmpty() ? "HOOK TEST PASS" : "HOOK TEST FAIL: " + String.join("; ", failures));
    }
}
