package com.ashley.cplots.api.util.helper;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.CurrencyInventory;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.RentAcceptorTypesFile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class RentPayments {
    /** Returns an error message, or null once a payment has completed. Server thread only. */
    public static String pay(Player player, RentAcceptorBlockEntity rent) {
        if (player == null || player.isSpectator()) return "Spectators cannot change rent.";
        try { return payChecked(player,rent); }
        catch(RuntimeException failure) {
            player.getInventory().setChanged();
            com.ashley.cplots.main.CPlots.LOGGER.error("Rent payment failed at {}; no new lease was committed",rent.getBlockPos(),failure);
            return "Rent payment failed. Contact an operator if the storage error continues.";
        }
    }

    private static String payChecked(Player player, RentAcceptorBlockEntity rent) {
        if (com.ashley.cplots.persistence.PersistentPlots.ledger().paused) return "Rent payments and new rentals are suspended during maintenance.";
        com.ashley.cplots.persistence.PersistentPlots.expire();
        if (rent.residentTeamID == null && !rent.fileKey.isEmpty() && !com.ashley.cplots.file.PlotsFile.list.containsKey(rent.fileKey))
            return "This plot definition is retired; contact an operator before renting.";
        rent.injectValuesFromFile();
        var team = RegionTeamHelper.getTeam(player);
        if (team == null) return TeamHelper.isFTBTeamsLoaded()
                ? "Create an FTB Teams party before renting." : "Create a team with /cplots team create <name> before renting.";
        var resident = rent.getResidentTeam();
        if (resident != null && !resident.getId().equals(team.getId())) return "This plot belongs to another team.";
        // A pending automatic reset must wipe the previous tenancy before anyone can take the plot over.
        if (resident == null && rent.autoPlotReset && !rent.isPlotReset && rent.regionProtector != null) {
            rent.refreshSystemTimeSeconds();
            int wait = rent.getTimeUntilPlotReset();
            return wait > 0 ? "This plot is being reset; try again in " + wait + " seconds."
                    : "This plot is waiting for its reset; contact an operator if this continues.";
        }
        if (resident == null && RentAcceptorTypeHelper.calculateRentTypeCount(player, rent.rentType)
                >= RentAcceptorTypesFile.getLimit(rent.rentType)) return "Your team has reached the limit for this rent type.";
        rent.refreshSystemTimeSeconds();
        if (resident != null && rent.getRemainingRentSeconds() >= rent.getMaxRentDurationSeconds()) return "Rent is already at or above the normal payment cap.";
        long cost = rent.getCostToRefillRentTime();
        ItemStack wallet = CurrencyHelper.getCurrentWallet(player);
        if (resident == null && !(wallet.getItem() instanceof WalletItem)) return "Initial payment requires a wallet.";
        var bank = resident != null ? rent.getBank() : null;
        var debit=prepare(wallet,bank==null ? null : bank.getCurrencyInventory(),cost);
        if(debit==null) return "Insufficient funds in wallet or connected bank.";
        com.ashley.cplots.persistence.PersistentPlots.payRent(rent,team,debit::charge,debit::refund);
        player.getInventory().setChanged();
        return null;
    }

    /** Preflight both balances before changing either one; subtraction avoids balance-sum overflow. */
    public static boolean withdraw(ItemStack wallet, CurrencyInventory bank, long cost) {
        var debit=prepare(wallet,bank,cost);
        if(debit==null) return false;
        try { debit.charge(); return true; }
        catch(RuntimeException failure) {
            try { debit.refund(); } catch(RuntimeException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
    }

    private static Withdrawal prepare(ItemStack wallet,CurrencyInventory bank,long cost) {
        if (cost < 0) return null;
        boolean validWallet = wallet.getItem() instanceof WalletItem;
        long available = validWallet ? Math.max(0, wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(), 0L)) : 0;
        long walletPayment = Math.min(available, cost);
        long bankPayment = cost - walletPayment;
        if (bankPayment > 0 && (bank == null || !bank.canWithdrawCurrency(bankPayment))) return null;
        return new Withdrawal(wallet,bank,walletPayment,bankPayment);
    }

    private static final class Withdrawal {
        final ItemStack wallet;
        final CurrencyInventory bank;
        final Long originalWallet;
        final long originalBank,walletPayment,bankPayment;
        boolean bankAttempted,walletAttempted;
        Withdrawal(ItemStack wallet,CurrencyInventory bank,long walletPayment,long bankPayment) {
            this.wallet=wallet; this.bank=bank; this.walletPayment=walletPayment; this.bankPayment=bankPayment;
            originalWallet=wallet.get(DataComponentRegistry.WALLET_CURRENCY.get());
            originalBank=bankPayment>0 ? bank.getCurrency() : 0;
        }
        void charge() {
            if(bankPayment>0) {
                bankAttempted=true; bank.withdrawCurrency(bankPayment);
                if(bank.getCurrency()!=originalBank-bankPayment) throw new IllegalStateException("Bank did not apply the quoted payment");
            }
            if(walletPayment>0) {
                walletAttempted=true;
                wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(),originalWallet-walletPayment);
            }
        }
        void refund() {
            if(walletAttempted) {
                if(originalWallet==null) wallet.remove(DataComponentRegistry.WALLET_CURRENCY.get());
                else wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(),originalWallet);
            }
            if(bankAttempted && bank.getCurrency()!=originalBank) bank.setCurrency(originalBank);
        }
    }
}

