package tasfiq.syxlorstudio.friendshield.client.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import tasfiq.syxlorstudio.friendshield.client.FriendShieldApp;
import tasfiq.syxlorstudio.friendshield.client.input.FriendShieldKeybinds;
import tasfiq.syxlorstudio.friendshield.client.server.ClientServerContextResolver;
import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.UiMode;
import tasfiq.syxlorstudio.friendshield.profile.MergeConflictPolicy;
import tasfiq.syxlorstudio.friendshield.profile.ProfileDocument;
import tasfiq.syxlorstudio.friendshield.profile.ProfileImportPreview;
import tasfiq.syxlorstudio.friendshield.service.ServiceResult;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Registers full client-side command parity under /friendshield and /fs.
 */
public final class FriendShieldCommands {
    private static final int PAGE_SIZE = 8;

    private FriendShieldCommands() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            registerRoot(dispatcher, "friendshield");
            registerRoot(dispatcher, "fs");
        });
    }

    private static void registerRoot(CommandDispatcher<FabricClientCommandSource> dispatcher, String rootName) {
        LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommandManager.literal(rootName)
                .executes(ctx -> showStatus(ctx.getSource()))
                .then(ClientCommandManager.literal("help").executes(ctx -> showHelp(ctx.getSource())))
                .then(ClientCommandManager.literal("gui").executes(ctx -> openGui(ctx.getSource())))
                .then(ClientCommandManager.literal("status").executes(ctx -> showStatus(ctx.getSource())))
                .then(ClientCommandManager.literal("keybinds").executes(ctx -> showKeybinds(ctx.getSource())))
                .then(ClientCommandManager.literal("undo").executes(ctx -> undoRemove(ctx.getSource())))
                .then(ClientCommandManager.literal("enable").executes(ctx -> setMaster(ctx.getSource(), true)))
                .then(ClientCommandManager.literal("disable").executes(ctx -> setMaster(ctx.getSource(), false)))
                .then(ClientCommandManager.literal("toggle").executes(ctx -> toggleMaster(ctx.getSource())))
                .then(buildToggleSubtree("protection",
                        s -> FriendShieldApp.get().settings().setAttackProtectionEnabled(s),
                        () -> FriendShieldApp.get().settings().toggleAttackProtectionEnabled()))
                .then(buildToggleSubtree("projectiles",
                        s -> FriendShieldApp.get().settings().setProjectileProtectionEnabled(s),
                        () -> FriendShieldApp.get().settings().toggleProjectileProtectionEnabled()))
                .then(buildToggleSubtree("trajectory",
                        s -> FriendShieldApp.get().settings().setProjectileTrajectoryCheckEnabled(s),
                        () -> FriendShieldApp.get().settings().setProjectileTrajectoryCheckEnabled(
                                !FriendShieldApp.get().settings().snapshot().projectileTrajectoryCheckEnabled())))
                .then(buildToggleSubtree("notifications",
                        s -> FriendShieldApp.get().settings().setBlockedAttackNotificationEnabled(s),
                        () -> FriendShieldApp.get().settings().toggleBlockedAttackNotificationEnabled()))
                .then(buildToggleSubtree("actionbar",
                        s -> FriendShieldApp.get().settings().setBlockedAttackActionbar(s),
                        () -> FriendShieldApp.get().settings().toggleBlockedAttackActionbar()))
                .then(buildToggleSubtree("diagnostics",
                        s -> FriendShieldApp.get().settings().setDiagnosticNotificationsEnabled(s),
                        () -> FriendShieldApp.get().settings().setDiagnosticNotificationsEnabled(
                                !FriendShieldApp.get().settings().snapshot().diagnosticNotificationsEnabled())))
                .then(ClientCommandManager.literal("uimode")
                        .then(ClientCommandManager.literal("custom")
                                .executes(ctx -> reply(ctx.getSource(), FriendShieldApp.get().settings().setUiMode(UiMode.CUSTOM))))
                        .then(ClientCommandManager.literal("vanilla")
                                .executes(ctx -> reply(ctx.getSource(), FriendShieldApp.get().settings().setUiMode(UiMode.VANILLA)))))
                .then(ClientCommandManager.literal("accent")
                        .then(ClientCommandManager.argument("hex", StringArgumentType.greedyString())
                                .executes(ctx -> reply(ctx.getSource(), FriendShieldApp.get().settings().setAccentColor(StringArgumentType.getString(ctx, "hex"))))))
                .then(buildListCommand())
                .then(buildAddCommand())
                .then(buildRemoveCommand())
                .then(buildFriendCommand())
                .then(buildServerAliasCommand())
                .then(buildProfileCommand());

        dispatcher.register(root);
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildToggleSubtree(
            String name,
            java.util.function.Function<Boolean, ServiceResult<GlobalSettings>> setter,
            java.util.function.Supplier<ServiceResult<GlobalSettings>> toggler
    ) {
        return ClientCommandManager.literal(name)
                .then(ClientCommandManager.literal("on").executes(ctx -> reply(ctx.getSource(), setter.apply(true))))
                .then(ClientCommandManager.literal("off").executes(ctx -> reply(ctx.getSource(), setter.apply(false))))
                .then(ClientCommandManager.literal("toggle").executes(ctx -> reply(ctx.getSource(), toggler.get())));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildListCommand() {
        return ClientCommandManager.literal("list")
                .executes(ctx -> listFriends(ctx.getSource(), "", 1))
                .then(ClientCommandManager.argument("filter", StringArgumentType.word())
                        .executes(ctx -> listFriends(ctx.getSource(), StringArgumentType.getString(ctx, "filter"), 1))
                        .then(ClientCommandManager.argument("page", IntegerArgumentType.integer(1))
                                .executes(ctx -> listFriends(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "filter"),
                                        IntegerArgumentType.getInteger(ctx, "page")))));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildAddCommand() {
        return ClientCommandManager.literal("add")
                .then(ClientCommandManager.argument("username", StringArgumentType.word())
                        .suggests(FriendShieldCommands::suggestOnlinePlayers)
                        .executes(ctx -> addFriend(ctx.getSource(), StringArgumentType.getString(ctx, "username"), FriendScopeType.GLOBAL))
                        .then(ClientCommandManager.literal("global")
                                .executes(ctx -> addFriend(ctx.getSource(), StringArgumentType.getString(ctx, "username"), FriendScopeType.GLOBAL)))
                        .then(ClientCommandManager.literal("server")
                                .executes(ctx -> addFriend(ctx.getSource(), StringArgumentType.getString(ctx, "username"), FriendScopeType.SERVER_ONLY))));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildRemoveCommand() {
        return ClientCommandManager.literal("remove")
                .then(ClientCommandManager.argument("friend", StringArgumentType.word())
                        .suggests(FriendShieldCommands::suggestFriends)
                        .executes(ctx -> {
                            String query = StringArgumentType.getString(ctx, "friend");
                            ServiceResult<FriendRecord> found = FriendShieldApp.get().friends().findByQuery(query);
                            if (!found.success()) {
                                return reply(ctx.getSource(), found);
                            }
                            return reply(ctx.getSource(), FriendShieldApp.get().friends().removeFriend(found.value().recordId()));
                        }));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildFriendCommand() {
        return ClientCommandManager.literal("friend")
                .then(ClientCommandManager.argument("friend", StringArgumentType.word())
                        .suggests(FriendShieldCommands::suggestFriends)
                        .then(ClientCommandManager.literal("info")
                                .executes(ctx -> showFriendInfo(ctx.getSource(), StringArgumentType.getString(ctx, "friend"))))
                        .then(ClientCommandManager.literal("protection")
                                .then(ClientCommandManager.literal("on").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().setProtectionEnabled(f.recordId(), true))))
                                .then(ClientCommandManager.literal("off").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().setProtectionEnabled(f.recordId(), false))))
                                .then(ClientCommandManager.literal("toggle").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().toggleProtectionEnabled(f.recordId())))))
                        .then(ClientCommandManager.literal("glow")
                                .then(ClientCommandManager.literal("on").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().setGlowEnabled(f.recordId(), true))))
                                .then(ClientCommandManager.literal("off").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().setGlowEnabled(f.recordId(), false))))
                                .then(ClientCommandManager.literal("toggle").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().toggleGlowEnabled(f.recordId())))))
                        .then(ClientCommandManager.literal("nametag")
                                .then(ClientCommandManager.literal("on").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().setNameTagEnabled(f.recordId(), true))))
                                .then(ClientCommandManager.literal("off").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().setNameTagEnabled(f.recordId(), false))))
                                .then(ClientCommandManager.literal("toggle").executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().toggleNameTagEnabled(f.recordId())))))
                        .then(ClientCommandManager.literal("color")
                                .then(ClientCommandManager.argument("hex", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            String hex = StringArgumentType.getString(ctx, "hex");
                                            return mutateFriend(ctx, f -> FriendShieldApp.get().friends().setNameTagColor(f.recordId(), hex));
                                        })))
                        .then(ClientCommandManager.literal("scope")
                                .then(ClientCommandManager.literal("global")
                                        .executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().setScopeGlobal(f.recordId()))))
                                .then(ClientCommandManager.literal("server")
                                        .executes(ctx -> mutateFriend(ctx, f -> FriendShieldApp.get().friends().setScopeServerOnly(
                                                f.recordId(), FriendShieldApp.get().friends().currentServerContext())))))
                        .then(ClientCommandManager.literal("server")
                                .then(ClientCommandManager.literal("add-current")
                                        .executes(ctx -> {
                                            ServerContext s = FriendShieldApp.get().friends().currentServerContext();
                                            if (!s.isConnected()) {
                                                ctx.getSource().sendError(Component.literal("[FriendShield] Not connected to a server or world"));
                                                return 0;
                                            }
                                            return mutateFriend(ctx, f -> FriendShieldApp.get().friends().addServerBinding(f.recordId(), s.normalizedKey()));
                                        }))
                                .then(ClientCommandManager.literal("add")
                                        .then(ClientCommandManager.argument("binding", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    String binding = StringArgumentType.getString(ctx, "binding");
                                                    return mutateFriend(ctx, f -> FriendShieldApp.get().friends().addServerBinding(f.recordId(), binding));
                                                })))
                                .then(ClientCommandManager.literal("remove")
                                        .then(ClientCommandManager.argument("binding", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    String binding = StringArgumentType.getString(ctx, "binding");
                                                    return mutateFriend(ctx, f -> FriendShieldApp.get().friends().removeServerBinding(f.recordId(), binding));
                                                })))));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildServerAliasCommand() {
        return ClientCommandManager.literal("server")
                .then(ClientCommandManager.literal("alias")
                        .then(ClientCommandManager.literal("add")
                                .then(ClientCommandManager.argument("label", StringArgumentType.word())
                                        .then(ClientCommandManager.argument("addr1", StringArgumentType.word())
                                                .then(ClientCommandManager.argument("addr2", StringArgumentType.word())
                                                        .executes(ctx -> reply(ctx.getSource(),
                                                                FriendShieldApp.get().settings().addServerAlias(
                                                                        StringArgumentType.getString(ctx, "label"),
                                                                        StringArgumentType.getString(ctx, "addr1"),
                                                                        StringArgumentType.getString(ctx, "addr2"))))))))
                        .then(ClientCommandManager.literal("remove")
                                .then(ClientCommandManager.argument("id", StringArgumentType.word())
                                        .executes(ctx -> reply(ctx.getSource(),
                                                FriendShieldApp.get().settings().removeNetworkProfile(StringArgumentType.getString(ctx, "id")))))));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildProfileCommand() {
        return ClientCommandManager.literal("profile")
                .then(ClientCommandManager.literal("list").executes(ctx -> listProfiles(ctx.getSource())))
                .then(ClientCommandManager.literal("export")
                        .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    ServiceResult<Path> res = FriendShieldApp.get().profiles().exportAll(name, name, true, false, false);
                                    return reply(ctx.getSource(), res);
                                })))
                .then(ClientCommandManager.literal("preview")
                        .then(ClientCommandManager.argument("file", StringArgumentType.word())
                                .suggests(FriendShieldCommands::suggestImportFiles)
                                .executes(ctx -> previewProfile(ctx.getSource(), StringArgumentType.getString(ctx, "file")))))
                .then(ClientCommandManager.literal("import")
                        .then(ClientCommandManager.argument("file", StringArgumentType.word())
                                .suggests(FriendShieldCommands::suggestImportFiles)
                                .then(ClientCommandManager.literal("merge")
                                        .executes(ctx -> reply(ctx.getSource(), FriendShieldApp.get().profiles().importMerge(
                                                StringArgumentType.getString(ctx, "file"), MergeConflictPolicy.KEEP_EXISTING, false))))
                                .then(ClientCommandManager.literal("merge-incoming")
                                        .executes(ctx -> reply(ctx.getSource(), FriendShieldApp.get().profiles().importMerge(
                                                StringArgumentType.getString(ctx, "file"), MergeConflictPolicy.PREFER_INCOMING, false))))
                                .then(ClientCommandManager.literal("replace")
                                        .executes(ctx -> {
                                            ctx.getSource().sendError(Component.literal(
                                                    "[FriendShield] Replace is destructive. Run '/fs profile import "
                                                            + StringArgumentType.getString(ctx, "file") + " replace --confirm' to proceed."));
                                            return 0;
                                        })
                                        .then(ClientCommandManager.literal("--confirm")
                                                .executes(ctx -> reply(ctx.getSource(), FriendShieldApp.get().profiles().importReplace(
                                                        StringArgumentType.getString(ctx, "file"), true, false)))))));
    }

    private static int openGui(FabricClientCommandSource source) {
        FriendShieldKeybinds.requestOpenGuiNextTick();
        source.sendFeedback(Component.literal("[FriendShield] Opening GUI...").withStyle(ChatFormatting.AQUA));
        return 1;
    }

    private static int showHelp(FabricClientCommandSource source) {
        source.sendFeedback(Component.literal("=== FriendShield Commands (/friendshield or /fs) ===").withStyle(ChatFormatting.AQUA));
        source.sendFeedback(Component.literal("/fs gui | status | enable | disable | toggle | uimode custom|vanilla | accent <hex>"));
        source.sendFeedback(Component.literal("/fs protection|projectiles|trajectory|notifications|actionbar on|off|toggle"));
        source.sendFeedback(Component.literal("/fs add <username> [global|server] | /fs remove <friend> | /fs undo"));
        source.sendFeedback(Component.literal("/fs list [filter] [page] | /fs friend <name> info|protection|glow|nametag|color|scope|server"));
        source.sendFeedback(Component.literal("/fs profile list|export <name>|preview <file>|import <file> merge|replace --confirm"));
        source.sendFeedback(Component.literal("/fs server alias add <label> <addr1> <addr2> | /fs keybinds"));
        return 1;
    }

    private static int showStatus(FabricClientCommandSource source) {
        FriendShieldApp app = FriendShieldApp.get();
        GlobalSettings s = app.settings().snapshot();
        ServerContext ctx = app.friends().currentServerContext();
        int count = app.friends().listAll().size();
        source.sendFeedback(Component.literal("[FriendShield] Master=" + onOff(s.masterEnabled())
                        + ", Melee=" + onOff(s.attackProtectionEnabled())
                        + ", Projectiles=" + onOff(s.projectileProtectionEnabled())
                        + ", Friends=" + count
                        + ", Server=" + (ctx.isConnected() ? ctx.normalizedKey() : "none"))
                .withStyle(ChatFormatting.AQUA));
        return 1;
    }

    private static int showKeybinds(FabricClientCommandSource source) {
        source.sendFeedback(Component.literal("[FriendShield] Keybinds (configure in Options -> Controls -> Key Binds):").withStyle(ChatFormatting.AQUA));
        for (FriendShieldKeybinds.KeybindInfo info : FriendShieldKeybinds.describeKeybinds()) {
            source.sendFeedback(Component.literal(" - " + info.actionName() + ": " + info.boundKey()));
        }
        return 1;
    }

    private static int setMaster(FabricClientCommandSource source, boolean enabled) {
        return reply(source, FriendShieldApp.get().settings().setMasterEnabled(enabled));
    }

    private static int toggleMaster(FabricClientCommandSource source) {
        return reply(source, FriendShieldApp.get().settings().toggleMasterEnabled());
    }

    private static int undoRemove(FabricClientCommandSource source) {
        return reply(source, FriendShieldApp.get().friends().undoLastRemoval());
    }

    private static int listFriends(FabricClientCommandSource source, String filter, int page) {
        List<FriendRecord> matches = FriendShieldApp.get().friends().search(filter, null);
        if (matches.isEmpty()) {
            source.sendFeedback(Component.literal("[FriendShield] No friends found.").withStyle(ChatFormatting.GRAY));
            return 1;
        }
        int totalPages = Math.max(1, (int) Math.ceil(matches.size() / (double) PAGE_SIZE));
        int safePage = Math.min(page, totalPages);
        int start = (safePage - 1) * PAGE_SIZE;
        int end = Math.min(matches.size(), start + PAGE_SIZE);

        source.sendFeedback(Component.literal("[FriendShield] Friends (page " + safePage + "/" + totalPages + "):").withStyle(ChatFormatting.AQUA));
        for (int i = start; i < end; i++) {
            FriendRecord f = matches.get(i);
            source.sendFeedback(Component.literal(" - " + f.displayName()
                    + " [" + f.identity().kind() + ", " + f.scope().type()
                    + ", prot=" + onOff(f.settings().protectionEnabled())
                    + ", glow=" + onOff(f.settings().glowEnabled())
                    + ", tag=" + f.settings().nameTagColor() + "]"));
        }
        return 1;
    }

    private static int addFriend(FabricClientCommandSource source, String username, FriendScopeType scopeType) {
        FriendShieldApp app = FriendShieldApp.get();
        ServerContext ctx = app.friends().currentServerContext();
        ObservedPlayer online = ClientServerContextResolver.findOnlinePlayer(Minecraft.getInstance(), username);
        return reply(source, app.friends().addFriend(username, online, scopeType, ctx, false));
    }

    private static int showFriendInfo(FabricClientCommandSource source, String query) {
        ServiceResult<FriendRecord> res = FriendShieldApp.get().friends().findByQuery(query);
        if (!res.success()) {
            return reply(source, res);
        }
        FriendRecord f = res.value();
        source.sendFeedback(Component.literal("[FriendShield] " + f.displayName()
                        + " (" + f.identity().primaryUsername() + ")")
                .withStyle(ChatFormatting.AQUA));
        source.sendFeedback(Component.literal(" Identity=" + f.identity().kind()
                + ", UUID=" + (f.identity().uuid() != null ? f.identity().uuid() : "unresolved")
                + ", Aliases=" + f.identity().aliases()));
        source.sendFeedback(Component.literal(" Scope=" + f.scope().type()
                + ", Bindings=" + f.scope().serverBindings()));
        source.sendFeedback(Component.literal(" Settings: prot=" + onOff(f.settings().protectionEnabled())
                + ", glow=" + onOff(f.settings().glowEnabled())
                + ", nametag=" + onOff(f.settings().nameTagEnabled())
                + ", color=" + f.settings().nameTagColor()));
        return 1;
    }

    private static int listProfiles(FabricClientCommandSource source) {
        FriendShieldApp app = FriendShieldApp.get();
        List<String> imports = app.profiles().listImportableFiles();
        List<String> exports = app.profiles().listExportedFiles();
        source.sendFeedback(Component.literal("[FriendShield] Importable (.fhprofile in imports/): "
                + (imports.isEmpty() ? "(none)" : String.join(", ", imports))).withStyle(ChatFormatting.AQUA));
        source.sendFeedback(Component.literal("[FriendShield] Exported (.fhprofile in exports/): "
                + (exports.isEmpty() ? "(none)" : String.join(", ", exports))).withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static int previewProfile(FabricClientCommandSource source, String file) {
        ServiceResult<ProfileImportPreview> res = FriendShieldApp.get().profiles().previewImport(file);
        if (!res.success()) {
            return reply(source, res);
        }
        ProfileImportPreview preview = res.value();
        ProfileDocument doc = preview.profile();
        source.sendFeedback(Component.literal("[FriendShield] Preview '" + doc.profileName() + "' (v"
                        + doc.formatVersion() + ", " + doc.friends().size() + " friends):")
                .withStyle(ChatFormatting.AQUA));
        source.sendFeedback(Component.literal(" +Add=" + preview.toAdd().size()
                + ", Unchanged=" + preview.unchanged().size()
                + ", Conflicts=" + preview.conflicts().size()
                + ", KeptSeparate=" + preview.keptSeparate().size()));
        for (String warning : preview.warnings()) {
            source.sendFeedback(Component.literal(" Warning: " + warning).withStyle(ChatFormatting.YELLOW));
        }
        return 1;
    }

    private static int mutateFriend(
            CommandContext<FabricClientCommandSource> ctx,
            java.util.function.Function<FriendRecord, ServiceResult<FriendRecord>> action
    ) {
        String query = StringArgumentType.getString(ctx, "friend");
        ServiceResult<FriendRecord> found = FriendShieldApp.get().friends().findByQuery(query);
        if (!found.success()) {
            return reply(ctx.getSource(), found);
        }
        return reply(ctx.getSource(), action.apply(found.value()));
    }

    private static int reply(FabricClientCommandSource source, ServiceResult<?> result) {
        if (result.success()) {
            source.sendFeedback(Component.literal("[FriendShield] " + result.message()).withStyle(ChatFormatting.GREEN));
            return 1;
        }
        source.sendError(Component.literal("[FriendShield] " + result.message()));
        return 0;
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayers(
            CommandContext<FabricClientCommandSource> ctx,
            SuggestionsBuilder builder
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                if (info.getProfile() != null) {
                    builder.suggest(info.getProfile().getName());
                }
            }
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestFriends(
            CommandContext<FabricClientCommandSource> ctx,
            SuggestionsBuilder builder
    ) {
        for (FriendRecord f : FriendShieldApp.get().friends().listAll()) {
            builder.suggest(f.identity().primaryUsername());
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestImportFiles(
            CommandContext<FabricClientCommandSource> ctx,
            SuggestionsBuilder builder
    ) {
        for (String file : FriendShieldApp.get().profiles().listImportableFiles()) {
            builder.suggest(file);
        }
        return builder.buildFuture();
    }
}
