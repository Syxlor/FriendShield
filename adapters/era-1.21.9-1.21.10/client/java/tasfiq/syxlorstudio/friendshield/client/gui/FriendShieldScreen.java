package tasfiq.syxlorstudio.friendshield.client.gui;

import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;
import tasfiq.syxlorstudio.friendshield.client.FriendShieldApp;
import tasfiq.syxlorstudio.friendshield.client.input.FriendShieldKeybinds;
import tasfiq.syxlorstudio.friendshield.client.server.ClientServerContextResolver;
import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.ServerBindingProfile;
import tasfiq.syxlorstudio.friendshield.model.UiMode;
import tasfiq.syxlorstudio.friendshield.profile.MergeConflictPolicy;
import tasfiq.syxlorstudio.friendshield.profile.ProfileDocument;
import tasfiq.syxlorstudio.friendshield.profile.ProfileImportPreview;
import tasfiq.syxlorstudio.friendshield.service.ServiceResult;
import tasfiq.syxlorstudio.friendshield.ui.FriendShieldController;
import tasfiq.syxlorstudio.friendshield.ui.FriendShieldController.ImportMode;
import tasfiq.syxlorstudio.friendshield.ui.FriendShieldController.Tab;
import tasfiq.syxlorstudio.friendshield.ui.UiTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import net.minecraft.world.entity.player.PlayerSkin;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * FriendShield configuration screen supporting Custom (accent-themed layered cards)
 * and Vanilla (native Minecraft widgets and translucent menu backdrop) UI modes.
 */
public final class FriendShieldScreen extends Screen {
    private static final ResourceLocation MOD_ICON =
            ResourceLocation.fromNamespaceAndPath(FriendShieldConstants.MOD_ID, "icon.png");

    private static final int PAD = 14;
    private static final int FRIENDS_PER_PAGE = 4;
    private static final String[] TAG_COLOR_PRESETS = {
            "#38BDF8", "#22C55E", "#F59E0B", "#F43F5E", "#A855F7", "#EAB308"
    };

    private final Screen parent;
    private final FriendShieldController ctrl;

    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int innerLeft;
    private int innerWidth;
    private int contentTop;

    public FriendShieldScreen(Screen parent) {
        super(Component.translatable("screen.friendshield.title"));
        this.parent = parent;
        this.ctrl = FriendShieldApp.get().controller();
        this.ctrl.clearToast();
    }

    private boolean isCustomMode() {
        return ctrl.uiMode() == UiMode.CUSTOM;
    }

    private UiTheme theme() {
        return ctrl.theme();
    }

    @Override
    protected void init() {
        this.clearWidgets();

        this.panelWidth = Math.max(500, Math.min(660, this.width - 24));
        this.panelHeight = Math.max(352, Math.min(410, this.height - 14));
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;
        this.innerLeft = this.panelLeft + PAD;
        this.innerWidth = this.panelWidth - PAD * 2;
        this.contentTop = this.panelTop + 72;

        buildPersistentHeader();
        buildTabBar();

        switch (ctrl.activeTab()) {
            case FRIENDS -> initFriendsTab();
            case PROTECTION -> initProtectionTab();
            case PROFILES -> initProfilesTab();
            case SETTINGS -> initSettingsTab();
            case FRIEND_SETTINGS -> initFriendSettingsTab();
        }
    }

    private AbstractWidget addBtn(
            int x,
            int y,
            int w,
            int h,
            String text,
            UiWidgets.ButtonVariant variant,
            boolean enabled,
            String tooltip,
            Runnable action
    ) {
        AbstractWidget widget;
        if (isCustomMode()) {
            UiWidgets.StyledButton btn = new UiWidgets.StyledButton(
                    this.font, x, y, w, h, Component.literal(text), variant, this::theme, action
            );
            btn.active = enabled;
            if (tooltip != null) {
                btn.setTooltip(Tooltip.create(Component.literal(tooltip)));
            }
            widget = btn;
        } else {
            Component label = variant == UiWidgets.ButtonVariant.DANGER
                    ? Component.literal(text).withStyle(ChatFormatting.RED)
                    : (variant == UiWidgets.ButtonVariant.TAB_ACTIVE
                        ? Component.literal(text).withStyle(ChatFormatting.AQUA)
                        : Component.literal(text));
            Button.Builder builder = Button.builder(label, b -> action.run()).bounds(x, y, w, h);
            if (tooltip != null) {
                builder.tooltip(Tooltip.create(Component.literal(tooltip)));
            }
            Button btn = builder.build();
            btn.active = enabled;
            widget = btn;
        }
        return addRenderableWidget(widget);
    }

    private AbstractWidget addToggle(
            int x,
            int y,
            int w,
            int h,
            String prefix,
            java.util.function.BooleanSupplier stateSupplier,
            boolean enabled,
            String tooltip,
            Runnable onToggle
    ) {
        AbstractWidget widget;
        if (isCustomMode()) {
            UiWidgets.PillToggleSwitch toggle = new UiWidgets.PillToggleSwitch(
                    this.font, x, y, w, h, prefix, stateSupplier, onToggle
            );
            toggle.active = enabled;
            if (tooltip != null) {
                toggle.setTooltip(Tooltip.create(Component.literal(tooltip)));
            }
            widget = toggle;
        } else {
            boolean on = stateSupplier.getAsBoolean();
            String raw = (prefix != null && !prefix.isEmpty())
                    ? prefix + ": " + (on ? "ON" : "OFF")
                    : (on ? "ON" : "OFF");
            Component comp = Component.literal(raw).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
            Button.Builder builder = Button.builder(comp, b -> onToggle.run()).bounds(x, y, w, h);
            if (tooltip != null) {
                builder.tooltip(Tooltip.create(Component.literal(tooltip)));
            }
            Button btn = builder.build();
            btn.active = enabled;
            widget = btn;
        }
        return addRenderableWidget(widget);
    }

    private void buildPersistentHeader() {
        FriendShieldApp app = FriendShieldApp.get();
        int closeX = panelLeft + panelWidth - PAD - 20;
        int headerY = panelTop + 8;

        addBtn(closeX, headerY, 20, 20, "X", UiWidgets.ButtonVariant.SUBTLE, true, "Close", this::onClose);

        addToggle(
                closeX - 118,
                headerY,
                112,
                20,
                "Master Shield",
                () -> app.settings().snapshot().masterEnabled(),
                true,
                "Enable or disable protection & friend visuals globally.",
                () -> {
                    ServiceResult<GlobalSettings> res = app.settings().toggleMasterEnabled();
                    ctrl.showToast(res.message(), !res.success(), false);
                    rebuildWidgets();
                }
        );
    }

    private void buildTabBar() {
        Tab[] tabs = {Tab.FRIENDS, Tab.PROTECTION, Tab.PROFILES, Tab.SETTINGS};
        String[] labels = {"Friends", "Protection", "Profiles", "Settings"};
        int gap = 6;
        int tabW = (innerWidth - gap * (tabs.length - 1)) / tabs.length;
        int y = panelTop + 42;

        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            boolean current = (ctrl.activeTab() == tab) || (tab == Tab.FRIENDS && ctrl.activeTab() == Tab.FRIEND_SETTINGS);
            addBtn(
                    innerLeft + i * (tabW + gap),
                    y,
                    tabW,
                    22,
                    labels[i],
                    current ? UiWidgets.ButtonVariant.TAB_ACTIVE : UiWidgets.ButtonVariant.TAB_INACTIVE,
                    !current,
                    null,
                    () -> {
                        ctrl.switchTab(tab);
                        rebuildWidgets();
                    }
            );
        }
    }

    // -------------------------------------------------------------------------
    // TAB 1: FRIENDS
    // -------------------------------------------------------------------------

    private void initFriendsTab() {
        FriendShieldApp app = FriendShieldApp.get();

        // Instant Quick-Add Bar
        int qy = contentTop + 8;
        int addBtnW = 92;
        int scopeBtnW = 104;
        int inputW = innerWidth - 16 - addBtnW - scopeBtnW - 12;

        QuickAddEditBox quickAddBox = new QuickAddEditBox(
                this.font, innerLeft + 8, qy, inputW, 18,
                Component.literal("IGN or UUID"),
                this::performInstantQuickAdd
        );
        quickAddBox.setHint(Component.literal("Enter IGN or UUID (press Enter)..."));
        quickAddBox.setMaxLength(36);
        quickAddBox.setValue(ctrl.quickAddInput());
        quickAddBox.setResponder(ctrl::setQuickAddInput);
        addRenderableWidget(quickAddBox);

        addBtn(
                innerLeft + 8 + inputW + 6,
                qy,
                scopeBtnW,
                18,
                ctrl.quickAddScope() == FriendScopeType.GLOBAL ? "Scope: Global" : "Scope: Server",
                UiWidgets.ButtonVariant.SECONDARY,
                true,
                "Toggle whether new friends apply globally or only on this server.",
                () -> {
                    ctrl.toggleQuickAddScope();
                    rebuildWidgets();
                }
        );

        addBtn(
                innerLeft + 8 + inputW + 6 + scopeBtnW + 6,
                qy,
                addBtnW,
                18,
                "+ Add Friend",
                UiWidgets.ButtonVariant.PRIMARY,
                true,
                null,
                this::performInstantQuickAdd
        );

        // Search & Filter Row
        int sy = contentTop + 42;
        int undoW = 58;
        int filterW = 96;
        int searchW = innerWidth - undoW - filterW - 12;

        EditBox searchBox = new EditBox(this.font, innerLeft, sy + 1, searchW, 18, Component.literal("Search"));
        searchBox.setHint(Component.literal("Search name or UUID..."));
        searchBox.setMaxLength(40);
        searchBox.setValue(ctrl.searchQuery());
        searchBox.setResponder(val -> {
            ctrl.setSearchQuery(val);
            this.rebuildWidgets();
        });
        addRenderableWidget(searchBox);

        String filterLabel = ctrl.scopeFilter() == null ? "Filter: All v"
                : (ctrl.scopeFilter() == FriendScopeType.GLOBAL ? "Filter: Global" : "Filter: Server");
        addBtn(innerLeft + searchW + 6, sy, filterW, 20, filterLabel, UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
            ctrl.cycleScopeFilter();
            rebuildWidgets();
        });

        addBtn(innerLeft + searchW + 6 + filterW + 6, sy, undoW, 20, "Undo", UiWidgets.ButtonVariant.SECONDARY,
                app.friends().hasUndoableRemoval(), "Restore most recently removed friend.", () -> {
                    ctrl.undoRemove();
                    rebuildWidgets();
                });

        // Friend List Row Cards
        int perPage = visibleFriendsPerPage();
        List<FriendRecord> filtered = app.friends().search(ctrl.searchQuery(), ctrl.scopeFilter());
        int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) perPage));
        if (ctrl.friendsPage() >= totalPages) {
            ctrl.setFriendsPage(totalPages - 1);
        }
        int startIdx = ctrl.friendsPage() * perPage;
        int endIdx = Math.min(filtered.size(), startIdx + perPage);

        int rowStartY = contentTop + 70;
        int rightEdge = innerLeft + innerWidth - 8;

        for (int i = startIdx; i < endIdx; i++) {
            FriendRecord friend = filtered.get(i);
            int curY = rowStartY + (i - startIdx) * 44;
            int btnY = curY + 9;

            int removeX = rightEdge - 56;
            int settingsX = removeX - 6 - 58;
            int protX = settingsX - 6 - 56;

            addToggle(protX, btnY, 56, 20, "", () -> friend.settings().protectionEnabled(), true,
                    "Toggle protection for " + friend.displayName(), () -> {
                        ServiceResult<FriendRecord> res = app.friends().toggleProtectionEnabled(friend.recordId());
                        ctrl.showToast(res.message(), !res.success(), false);
                        rebuildWidgets();
                    });

            addBtn(settingsX, btnY, 58, 20, "Settings", UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                ctrl.openFriendSettings(friend);
                rebuildWidgets();
            });

            addBtn(removeX, btnY, 56, 20, "Remove", UiWidgets.ButtonVariant.DANGER, true, null, () -> {
                ctrl.removeFriendImmediate(friend.recordId());
                rebuildWidgets();
            });
        }

        // Bottom Bar
        int bottomY = panelTop + panelHeight - 30;
        addBtn(innerLeft, bottomY, 52, 20, "< Prev", UiWidgets.ButtonVariant.SUBTLE, ctrl.friendsPage() > 0, null, () -> {
            ctrl.setFriendsPage(ctrl.friendsPage() - 1);
            rebuildWidgets();
        });

        addBtn(innerLeft + 114, bottomY, 52, 20, "Next >", UiWidgets.ButtonVariant.SUBTLE, ctrl.friendsPage() + 1 < totalPages, null, () -> {
            ctrl.setFriendsPage(ctrl.friendsPage() + 1);
            rebuildWidgets();
        });

        if (ctrl.isToastActive() && ctrl.toastShowUndo() && app.friends().hasUndoableRemoval()) {
            addBtn(innerLeft + innerWidth - 54, bottomY, 54, 20, "Undo", UiWidgets.ButtonVariant.PRIMARY, true, null, () -> {
                ctrl.undoRemove();
                rebuildWidgets();
            });
        }
    }

    private void performInstantQuickAdd() {
        ObservedPlayer online = ClientServerContextResolver.findOnlinePlayer(this.minecraft, ctrl.quickAddInput());
        ctrl.quickAdd(online);
        rebuildWidgets();
    }

    // -------------------------------------------------------------------------
    // SUB-VIEW: FRIEND SETTINGS
    // -------------------------------------------------------------------------

    private void initFriendSettingsTab() {
        FriendShieldApp app = FriendShieldApp.get();
        FriendRecord friend = app.friends().getIndexSnapshot().findByRecordId(ctrl.selectedFriendId());
        if (friend == null) {
            ctrl.switchTab(Tab.FRIENDS);
            rebuildWidgets();
            return;
        }

        addBtn(innerLeft, contentTop, 74, 20, "<- Back", UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
            ctrl.switchTab(Tab.FRIENDS);
            rebuildWidgets();
        });

        addBtn(innerLeft + innerWidth - 70, contentTop, 70, 20, "Remove", UiWidgets.ButtonVariant.DANGER, true, null, () -> {
            ctrl.removeFriendImmediate(friend.recordId());
            rebuildWidgets();
        });

        int card1Y = contentTop + 30;
        int switchX = innerLeft + innerWidth - 12 - 64;

        addToggle(switchX, card1Y + 10, 64, 18, "", () -> friend.settings().protectionEnabled(), true, null, () -> {
            ServiceResult<FriendRecord> res = app.friends().toggleProtectionEnabled(friend.recordId());
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        addToggle(switchX, card1Y + 34, 64, 18, "", () -> friend.settings().glowEnabled(), true, null, () -> {
            ServiceResult<FriendRecord> res = app.friends().toggleGlowEnabled(friend.recordId());
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        addToggle(switchX, card1Y + 58, 64, 18, "", () -> friend.settings().nameTagEnabled(), true, null, () -> {
            ServiceResult<FriendRecord> res = app.friends().toggleNameTagEnabled(friend.recordId());
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        int editY = card1Y + 94;
        EditBox displayBox = new EditBox(this.font, innerLeft + 12, editY, 132, 18, Component.literal("Display Name"));
        displayBox.setMaxLength(32);
        displayBox.setValue(ctrl.editDisplayName());
        displayBox.setResponder(ctrl::setEditDisplayName);
        addRenderableWidget(displayBox);

        addBtn(innerLeft + 150, editY, 46, 18, "Save", UiWidgets.ButtonVariant.PRIMARY, true, null, () -> {
            ServiceResult<FriendRecord> res = app.friends().setDisplayName(friend.recordId(), ctrl.editDisplayName());
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        int colorStartX = innerLeft + 216;
        EditBox colorBox = new EditBox(this.font, colorStartX, editY, 64, 18, Component.literal("Color Hex"));
        colorBox.setMaxLength(7);
        colorBox.setValue(ctrl.editColorHex());
        colorBox.setResponder(ctrl::setEditColorHex);
        addRenderableWidget(colorBox);

        addBtn(colorStartX + 68, editY, 44, 18, "Set", UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
            ServiceResult<FriendRecord> res = app.friends().setNameTagColor(friend.recordId(), ctrl.editColorHex());
            FriendRecord updated = app.friends().getIndexSnapshot().findByRecordId(friend.recordId());
            if (updated != null) {
                ctrl.setEditColorHex(updated.settings().nameTagColor());
            }
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        int swatchX = colorStartX + 118;
        for (int i = 0; i < TAG_COLOR_PRESETS.length; i++) {
            String hex = TAG_COLOR_PRESETS[i];
            int rgb = Integer.parseInt(hex.substring(1), 16);
            UiWidgets.StyledButton swatch = new UiWidgets.StyledButton(
                    this.font, swatchX + i * 20, editY, 16, 18,
                    Component.empty(), UiWidgets.ButtonVariant.SUBTLE, this::theme, rgb,
                    () -> {
                        ctrl.setEditColorHex(hex);
                        ServiceResult<FriendRecord> res = app.friends().setNameTagColor(friend.recordId(), hex);
                        ctrl.showToast(res.message(), !res.success(), false);
                        rebuildWidgets();
                    }
            );
            swatch.setTooltip(Tooltip.create(Component.literal("Set color " + hex)));
            addRenderableWidget(swatch);
        }

        // Card 2: Scope & Bindings
        int card2Y = contentTop + 170;
        boolean isGlobal = friend.scope().type() == FriendScopeType.GLOBAL;
        addBtn(innerLeft + 12, card2Y + 22, 92, 18, "Global",
                isGlobal ? UiWidgets.ButtonVariant.PRIMARY : UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                    ServiceResult<FriendRecord> res = app.friends().setScopeGlobal(friend.recordId());
                    ctrl.showToast(res.message(), !res.success(), false);
                    rebuildWidgets();
                });

        addBtn(innerLeft + 110, card2Y + 22, 92, 18, "Server-Only",
                !isGlobal ? UiWidgets.ButtonVariant.PRIMARY : UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                    ServiceResult<FriendRecord> res = app.friends().setScopeServerOnly(friend.recordId(), app.friends().currentServerContext());
                    ctrl.showToast(res.message(), !res.success(), false);
                    rebuildWidgets();
                });

        ServerContext currentCtx = app.friends().currentServerContext();
        addBtn(innerLeft + innerWidth - 12 - 128, card2Y + 22, 128, 18, "+ Bind Current Server",
                UiWidgets.ButtonVariant.SECONDARY, currentCtx.isConnected(), null, () -> {
                    ServiceResult<FriendRecord> res = app.friends().addServerBinding(friend.recordId(), currentCtx.normalizedKey());
                    ctrl.showToast(res.message(), !res.success(), false);
                    rebuildWidgets();
                });

        EditBox bindBox = new EditBox(this.font, innerLeft + 12, card2Y + 46, 190, 18, Component.literal("Server Address"));
        bindBox.setHint(Component.literal("play.server.net:25565"));
        bindBox.setMaxLength(120);
        bindBox.setValue(ctrl.editServerBindingInput());
        bindBox.setResponder(ctrl::setEditServerBindingInput);
        addRenderableWidget(bindBox);

        addBtn(innerLeft + 208, card2Y + 46, 62, 18, "+ Add", UiWidgets.ButtonVariant.PRIMARY, true, null, () -> {
            ServiceResult<FriendRecord> res = app.friends().addServerBinding(friend.recordId(), ctrl.editServerBindingInput());
            if (res.success()) {
                ctrl.setEditServerBindingInput("");
            }
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        if (!friend.scope().serverBindings().isEmpty()) {
            String firstBinding = friend.scope().serverBindings().iterator().next();
            addBtn(innerLeft + innerWidth - 12 - 116, card2Y + 46, 116, 18, "Remove Binding",
                    UiWidgets.ButtonVariant.DANGER, true, null, () -> {
                        ServiceResult<FriendRecord> res = app.friends().removeServerBinding(friend.recordId(), firstBinding);
                        ctrl.showToast(res.message(), !res.success(), false);
                        rebuildWidgets();
                    });
        }
    }

    // -------------------------------------------------------------------------
    // TAB 2: PROTECTION
    // -------------------------------------------------------------------------

    private void initProtectionTab() {
        FriendShieldApp app = FriendShieldApp.get();
        GlobalSettings settings = app.settings().snapshot();
        int switchX = innerLeft + innerWidth - 12 - 64;

        int card1Y = contentTop;
        addToggle(switchX, card1Y + 26, 64, 20, "", () -> app.settings().snapshot().attackProtectionEnabled(), true, null, () -> {
            ServiceResult<GlobalSettings> res = app.settings().toggleAttackProtectionEnabled();
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        addToggle(switchX, card1Y + 60, 64, 20, "", () -> app.settings().snapshot().projectileProtectionEnabled(), true, null, () -> {
            ServiceResult<GlobalSettings> res = app.settings().toggleProjectileProtectionEnabled();
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        addToggle(switchX, card1Y + 94, 64, 20, "", () -> app.settings().snapshot().projectileTrajectoryCheckEnabled(),
                settings.projectileProtectionEnabled(), "Requires Projectile Launch Protection to be ON.", () -> {
                    ServiceResult<GlobalSettings> res = app.settings().toggleProjectileTrajectoryCheckEnabled();
                    ctrl.showToast(res.message(), !res.success(), false);
                    rebuildWidgets();
                });

        int card2Y = contentTop + 140;
        addToggle(switchX, card2Y + 26, 64, 20, "", () -> app.settings().snapshot().blockedAttackNotificationEnabled(), true, null, () -> {
            ServiceResult<GlobalSettings> res = app.settings().toggleBlockedAttackNotificationEnabled();
            ctrl.showToast(res.message(), !res.success(), false);
            rebuildWidgets();
        });

        addToggle(switchX, card2Y + 60, 64, 20, "", () -> app.settings().snapshot().blockedAttackActionbar(),
                settings.blockedAttackNotificationEnabled(), "Show blocked attack feedback in actionbar (ON) or chat (OFF).", () -> {
                    ServiceResult<GlobalSettings> res = app.settings().toggleBlockedAttackActionbar();
                    ctrl.showToast(res.message(), !res.success(), false);
                    rebuildWidgets();
                });
    }

    // -------------------------------------------------------------------------
    // TAB 3: PROFILES
    // -------------------------------------------------------------------------

    private void initProfilesTab() {
        FriendShieldApp app = FriendShieldApp.get();
        ctrl.syncProfileFiles();

        int colGap = 10;
        int colW = (innerWidth - colGap) / 2;
        int leftX = innerLeft;
        int rightX = innerLeft + colW + colGap;
        int cardY = contentTop;
        int cardH = 224;

        // Left Card: Export
        int lx = leftX + 10;
        int lw = colW - 20;

        EditBox profileNameBox = new EditBox(this.font, lx, cardY + 34, lw, 18, Component.literal("Profile Name"));
        profileNameBox.setHint(Component.literal("My Friends"));
        profileNameBox.setMaxLength(32);
        profileNameBox.setValue(ctrl.exportProfileName());
        profileNameBox.setResponder(ctrl::setExportProfileName);
        addRenderableWidget(profileNameBox);

        EditBox fileNameBox = new EditBox(this.font, lx, cardY + 70, lw, 18, Component.literal("File Name"));
        fileNameBox.setHint(Component.literal("my_friends"));
        fileNameBox.setMaxLength(64);
        fileNameBox.setValue(ctrl.exportFileName());
        fileNameBox.setResponder(ctrl::setExportFileName);
        addRenderableWidget(fileNameBox);

        int optW = (lw - 8) / 3;
        int optY = cardY + 108;
        addBtn(lx, optY, optW, 18, "UUIDs: " + (ctrl.exportIncludeUuids() ? "ON" : "OFF"),
                ctrl.exportIncludeUuids() ? UiWidgets.ButtonVariant.PRIMARY : UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                    ctrl.toggleExportIncludeUuids();
                    rebuildWidgets();
                });
        addBtn(lx + optW + 4, optY, optW, 18, "Servers: " + (ctrl.exportIncludeBindings() ? "ON" : "OFF"),
                ctrl.exportIncludeBindings() ? UiWidgets.ButtonVariant.PRIMARY : UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                    ctrl.toggleExportIncludeBindings();
                    rebuildWidgets();
                });
        addBtn(lx + (optW + 4) * 2, optY, optW, 18, "Settings: " + (ctrl.exportIncludeGlobalSettings() ? "ON" : "OFF"),
                ctrl.exportIncludeGlobalSettings() ? UiWidgets.ButtonVariant.PRIMARY : UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                    ctrl.toggleExportIncludeGlobalSettings();
                    rebuildWidgets();
                });

        int expActY = cardY + cardH - 30;
        int expBtnW = (lw - 6) / 2 + 12;
        int copyBtnW = lw - 6 - expBtnW;
        addBtn(lx, expActY, expBtnW, 20, "Export .fhprofile", UiWidgets.ButtonVariant.PRIMARY, true, null, () -> {
            ctrl.exportProfile();
            rebuildWidgets();
        });

        boolean hasExport = ctrl.lastExportedPath() != null && Files.isRegularFile(ctrl.lastExportedPath());
        addBtn(lx + expBtnW + 6, expActY, copyBtnW, 20, "Copy JSON", UiWidgets.ButtonVariant.SECONDARY, hasExport,
                "Copy exported .fhprofile JSON to clipboard.", () -> {
                    String json = ctrl.readLastExportJsonForClipboard();
                    if (json != null && this.minecraft != null) {
                        this.minecraft.keyboardHandler.setClipboard(json);
                    }
                    rebuildWidgets();
                });

        // Right Card: Import
        int rx = rightX + 10;
        int rw = colW - 20;
        int pasteW = 74;
        int selW = rw - pasteW - 6;
        String fileBtnLabel = ctrl.selectedImportFile() == null ? "No files in imports/" : ctrl.selectedImportFile();

        addBtn(rx, cardY + 34, selW, 18, fileBtnLabel, UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
            ctrl.cycleImportFile();
            rebuildWidgets();
        });

        addBtn(rx + selW + 6, cardY + 34, pasteW, 18, "Paste JSON", UiWidgets.ButtonVariant.SECONDARY, true,
                "Validate and stage .fhprofile JSON from clipboard.", () -> {
                    if (this.minecraft != null) {
                        ctrl.stageClipboardJson(this.minecraft.keyboardHandler.getClipboard());
                        rebuildWidgets();
                    }
                });

        int modeY = cardY + 70;
        int segW = (rw - 8) / 3;
        addBtn(rx, modeY, segW, 18, "Merge",
                ctrl.importMode() == ImportMode.MERGE ? UiWidgets.ButtonVariant.PRIMARY : UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                    ctrl.setImportMode(ImportMode.MERGE);
                    rebuildWidgets();
                });
        addBtn(rx + segW + 4, modeY, segW, 18, "Replace All",
                ctrl.importMode() == ImportMode.REPLACE ? UiWidgets.ButtonVariant.DANGER : UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                    ctrl.setImportMode(ImportMode.REPLACE);
                    rebuildWidgets();
                });
        addBtn(rx + (segW + 4) * 2, modeY, segW, 18,
                ctrl.mergePolicy() == MergeConflictPolicy.KEEP_EXISTING ? "Keep Local" : "Use New",
                UiWidgets.ButtonVariant.SUBTLE, ctrl.importMode() == ImportMode.MERGE,
                "Conflict handling during Merge.", () -> {
                    ctrl.toggleMergePolicy();
                    rebuildWidgets();
                });

        int impActY = cardY + cardH - 30;
        int prevBtnW = (rw - 6) / 2 - 10;
        int applyBtnW = rw - 6 - prevBtnW;
        boolean hasImport = ctrl.selectedImportFile() != null;

        addBtn(rx, impActY, prevBtnW, 20, "Preview", UiWidgets.ButtonVariant.SECONDARY, hasImport, null, () -> {
            ctrl.previewSelectedImport();
            rebuildWidgets();
        });

        String applyLabel = ctrl.importMode() == ImportMode.MERGE
                ? "Apply Import"
                : (ctrl.confirmReplaceArmed() ? "Confirm Replace" : "Apply Replace");
        UiWidgets.ButtonVariant applyVariant = ctrl.importMode() == ImportMode.MERGE
                ? UiWidgets.ButtonVariant.PRIMARY
                : UiWidgets.ButtonVariant.DANGER;
        addBtn(rx + prevBtnW + 6, impActY, applyBtnW, 20, applyLabel, applyVariant, hasImport, null, () -> {
            ctrl.applySelectedImport();
            rebuildWidgets();
        });

        int utilY = contentTop + 234;
        addBtn(innerLeft + innerWidth - 154, utilY, 154, 20, "Open Import/Export Folder",
                UiWidgets.ButtonVariant.SECONDARY, true, app.rootDir().toAbsolutePath().toString(),
                () -> openDirectory(app.rootDir()));
    }

    // -------------------------------------------------------------------------
    // TAB 4: SETTINGS (Appearance + Keybinds + Aliases + System)
    // -------------------------------------------------------------------------

    private void initSettingsTab() {
        FriendShieldApp app = FriendShieldApp.get();

        // Card 1: Appearance & Theme (contentTop, h = 58)
        int card1Y = contentTop;
        boolean customMode = isCustomMode();
        int rightEdge = innerLeft + innerWidth - 10;

        addBtn(rightEdge - 144, card1Y + 8, 68, 18, "Custom",
                customMode ? UiWidgets.ButtonVariant.PRIMARY : UiWidgets.ButtonVariant.SECONDARY,
                true, "Use FriendShield layered dark-navy cards & accent theme.", () -> {
                    ctrl.setUiMode(UiMode.CUSTOM);
                    rebuildWidgets();
                });
        addBtn(rightEdge - 70, card1Y + 8, 70, 18, "Vanilla",
                !customMode ? UiWidgets.ButtonVariant.PRIMARY : UiWidgets.ButtonVariant.SECONDARY,
                true, "Use Minecraft's native vanilla buttons & backdrop style.", () -> {
                    ctrl.setUiMode(UiMode.VANILLA);
                    rebuildWidgets();
                });

        // Accent color presets + hex input (active in Custom mode)
        int accY = card1Y + 32;
        int setBtnW = 40;
        int hexBoxW = 62;
        int hexX = rightEdge - setBtnW - 4 - hexBoxW;
        int swatchStart = hexX - (UiTheme.ACCENT_PRESETS.size() * 20) - 6;

        for (int i = 0; i < UiTheme.ACCENT_PRESETS.size(); i++) {
            UiTheme.AccentPreset preset = UiTheme.ACCENT_PRESETS.get(i);
            int rgb = Integer.parseInt(preset.hex().substring(1), 16);
            UiWidgets.StyledButton swatch = new UiWidgets.StyledButton(
                    this.font, swatchStart + i * 20, accY, 16, 18,
                    Component.empty(), UiWidgets.ButtonVariant.SUBTLE, this::theme, rgb,
                    () -> {
                        ctrl.applyAccentColor(preset.hex());
                        rebuildWidgets();
                    }
            );
            swatch.active = customMode;
            swatch.setTooltip(Tooltip.create(Component.literal(preset.name() + " (" + preset.hex() + ")")));
            addRenderableWidget(swatch);
        }

        EditBox accentBox = new EditBox(this.font, hexX, accY, hexBoxW, 18, Component.literal("Accent Hex"));
        accentBox.setMaxLength(7);
        accentBox.setValue(ctrl.accentHexInput());
        accentBox.setResponder(ctrl::setAccentHexInput);
        accentBox.active = customMode;
        addRenderableWidget(accentBox);

        addBtn(rightEdge - setBtnW, accY, setBtnW, 18, "Set", UiWidgets.ButtonVariant.SECONDARY, customMode,
                "Apply custom hex accent color", () -> {
                    ctrl.applyAccentColor(ctrl.accentHexInput());
                    rebuildWidgets();
                });

        // Card 2: Keybinds & Commands (contentTop + 64, h = 76)
        int card2Y = contentTop + 64;
        addBtn(innerLeft + 10, card2Y + 52, 174, 18, "Open Minecraft Key Binds...",
                UiWidgets.ButtonVariant.SECONDARY, true, null, () -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new KeyBindsScreen(this, this.minecraft.options));
                    }
                });

        // Card 3: Server Network Aliases (contentTop + 146, h = 96)
        int card3Y = contentTop + 146;
        int ax = innerLeft + 10;
        int aw = innerWidth - 20;
        int addW = 54;
        int fieldGap = 6;
        int labelW = 92;
        int addrW = (aw - addW - labelW - fieldGap * 3) / 2;
        int inputY = card3Y + 34;

        EditBox labelBox = new EditBox(this.font, ax, inputY, labelW, 18, Component.literal("Network Label"));
        labelBox.setHint(Component.literal("Label"));
        labelBox.setMaxLength(32);
        labelBox.setValue(ctrl.aliasLabelInput());
        labelBox.setResponder(ctrl::setAliasLabelInput);
        addRenderableWidget(labelBox);

        EditBox addr1Box = new EditBox(this.font, ax + labelW + fieldGap, inputY, addrW, 18, Component.literal("Primary Address"));
        addr1Box.setHint(Component.literal("play.net"));
        addr1Box.setMaxLength(100);
        addr1Box.setValue(ctrl.aliasAddr1Input());
        addr1Box.setResponder(ctrl::setAliasAddr1Input);
        addRenderableWidget(addr1Box);

        EditBox addr2Box = new EditBox(this.font, ax + labelW + fieldGap * 2 + addrW, inputY, addrW, 18, Component.literal("Linked Proxy"));
        addr2Box.setHint(Component.literal("eu.play.net"));
        addr2Box.setMaxLength(100);
        addr2Box.setValue(ctrl.aliasAddr2Input());
        addr2Box.setResponder(ctrl::setAliasAddr2Input);
        addRenderableWidget(addr2Box);

        addBtn(ax + aw - addW, inputY, addW, 18, "+ Add", UiWidgets.ButtonVariant.PRIMARY, true, null, () -> {
            ctrl.addNetworkAlias();
            rebuildWidgets();
        });

        List<ServerBindingProfile> profiles = app.settings().snapshot().networkProfiles();
        if (!profiles.isEmpty()) {
            ServerBindingProfile first = profiles.get(0);
            addBtn(ax + aw - 56, card3Y + 62, 56, 18, "Remove", UiWidgets.ButtonVariant.DANGER, true, null, () -> {
                ServiceResult<GlobalSettings> res = app.settings().removeNetworkProfile(first.id());
                ctrl.showToast(res.message(), !res.success(), false);
                rebuildWidgets();
            });
        }

        // Card 4: System & Diagnostics (contentTop + 248, h = 44)
        int card4Y = contentTop + 248;
        int openCfgW = 120;
        int switchW = 64;
        int openCfgX = innerLeft + innerWidth - 10 - openCfgW;
        int diagSwitchX = openCfgX - 8 - switchW;

        addToggle(diagSwitchX, card4Y + 13, switchW, 18, "",
                () -> app.settings().snapshot().diagnosticNotificationsEnabled(), true, null, () -> {
                    boolean next = !app.settings().snapshot().diagnosticNotificationsEnabled();
                    ServiceResult<GlobalSettings> res = app.settings().setDiagnosticNotificationsEnabled(next);
                    ctrl.showToast(res.message(), !res.success(), false);
                    rebuildWidgets();
                });

        addBtn(openCfgX, card4Y + 13, openCfgW, 18, "Open Config Folder",
                UiWidgets.ButtonVariant.SECONDARY, true, app.rootDir().toAbsolutePath().toString(),
                () -> openDirectory(app.rootDir()));
    }

    private void openDirectory(Path dir) {
        try {
            Files.createDirectories(dir);
            Util.getPlatform().openPath(dir);
            ctrl.showToast("Opened folder: " + dir.getFileName(), false, false);
        } catch (Exception ex) {
            ctrl.showToast("Unable to open folder: " + ex.getMessage(), true, false);
        }
    }

    // -------------------------------------------------------------------------
    // RENDERING
    // -------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (isCustomMode()) {
            graphics.fill(0, 0, this.width, this.height, UiTheme.BG_SCRIM);
        } else {
            super.renderBackground(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        UiTheme theme = theme();
        boolean custom = isCustomMode();

        if (custom) {
            graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, UiTheme.BG_MODAL);
            graphics.fill(panelLeft + 1, panelTop + 1, panelLeft + panelWidth - 1, panelTop + 36, UiTheme.BG_HEADER);
            graphics.fill(panelLeft + 1, panelTop + 36, panelLeft + panelWidth - 1, panelTop + 37, UiTheme.BORDER_SUBTLE);
            UiWidgets.drawOutline(graphics, panelLeft, panelTop, panelWidth, panelHeight, theme.accentArgb());
        } else {
            graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0x80000000);
            UiWidgets.drawOutline(graphics, panelLeft, panelTop, panelWidth, panelHeight, 0xFF555555);
            graphics.fill(panelLeft + 1, panelTop + 36, panelLeft + panelWidth - 1, panelTop + 37, 0xFF555555);
        }

        switch (ctrl.activeTab()) {
            case FRIENDS -> drawFriendsCards(graphics);
            case FRIEND_SETTINGS -> drawFriendSettingsCards(graphics);
            case PROTECTION -> drawProtectionCards(graphics);
            case PROFILES -> drawProfilesCards(graphics);
            case SETTINGS -> drawSettingsCards(graphics);
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        drawHeaderText(graphics, theme, custom);
        switch (ctrl.activeTab()) {
            case FRIENDS -> drawFriendsText(graphics, theme);
            case FRIEND_SETTINGS -> drawFriendSettingsText(graphics, theme);
            case PROTECTION -> drawProtectionText(graphics, theme);
            case PROFILES -> drawProfilesText(graphics, theme);
            case SETTINGS -> drawSettingsText(graphics, theme);
        }
    }

    private void drawSectionCard(GuiGraphics graphics, int x, int y, int w, int h) {
        if (isCustomMode()) {
            UiWidgets.drawCard(graphics, x, y, w, h);
        } else {
            graphics.fill(x, y, x + w, y + h, 0x55000000);
            UiWidgets.drawOutline(graphics, x, y, w, h, 0xFF444444);
        }
    }

    private void drawHeaderText(GuiGraphics graphics, UiTheme theme, boolean custom) {
        FriendShieldApp app = FriendShieldApp.get();
        int count = app.friends().listAll().size();
        ServerContext ctx = app.friends().currentServerContext();

        // Integrated official mod logo in header
        graphics.blit(RenderPipelines.GUI_TEXTURED, MOD_ICON, innerLeft, panelTop + 10, 0.0f, 0.0f, 16, 16, 16, 16);

        int titleX = innerLeft + 22;
        graphics.drawString(font, "FriendShield", titleX, panelTop + 14, UiTheme.TEXT_PRIMARY, false);

        String friendCountText = count + (count == 1 ? " Friend" : " Friends");
        String serverLabel = formatCompactServerLabel(ctx);
        String trustLabel = ctx.isConnected() ? (ctx.onlineModeLikely() ? "Authenticated" : "Offline") : "Standby";
        String badgeText = friendCountText + " \u2022 " + serverLabel + " \u2022 " + trustLabel;

        int badgeX = titleX + font.width("FriendShield") + 8;
        int maxBadgeW = (panelLeft + panelWidth - PAD - 144) - badgeX;
        if (maxBadgeW > 40) {
            String clipped = font.width(badgeText) > maxBadgeW - 10
                    ? font.plainSubstrByWidth(badgeText, maxBadgeW - 14) + ".."
                    : badgeText;
            int bg = custom ? theme.badgeBg() : 0x66000000;
            int fg = custom ? theme.accentArgb() : 0xFFE2E8F0;
            UiWidgets.drawBadge(graphics, font, clipped, badgeX, panelTop + 11, bg, fg);
        }
    }

    private static String formatCompactServerLabel(ServerContext ctx) {
        if (!ctx.isConnected()) {
            return "Menu";
        }
        String key = ctx.normalizedKey();
        if (key.startsWith("remote:")) {
            String host = key.substring("remote:".length());
            if (host.endsWith(":25565")) {
                host = host.substring(0, host.length() - ":25565".length());
            }
            return host;
        }
        if (key.startsWith("singleplayer:")) {
            return "Singleplayer";
        }
        if (key.startsWith("lan:")) {
            return "LAN";
        }
        return key;
    }

    private int visibleFriendsPerPage() {
        int availableForRows = (panelTop + panelHeight - 36) - (contentTop + 70);
        return Math.max(2, Math.min(FRIENDS_PER_PAGE, (availableForRows + 6) / 44));
    }

    private void drawFriendsCards(GuiGraphics graphics) {
        drawSectionCard(graphics, innerLeft, contentTop, innerWidth, 34);

        int perPage = visibleFriendsPerPage();
        List<FriendRecord> filtered = FriendShieldApp.get().friends().search(ctrl.searchQuery(), ctrl.scopeFilter());
        int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) perPage));
        int page = Math.min(ctrl.friendsPage(), totalPages - 1);
        int startIdx = page * perPage;
        int endIdx = Math.min(filtered.size(), startIdx + perPage);

        int rowStartY = contentTop + 70;
        if (filtered.isEmpty()) {
            drawSectionCard(graphics, innerLeft, rowStartY, innerWidth, 62);
        } else {
            for (int i = startIdx; i < endIdx; i++) {
                FriendRecord friend = filtered.get(i);
                int curY = rowStartY + (i - startIdx) * 44;
                drawSectionCard(graphics, innerLeft, curY, innerWidth, 38);
                graphics.fill(innerLeft + 1, curY + 5, innerLeft + 4, curY + 33, friend.settings().argb());
            }
        }
    }

    private void drawFriendsText(GuiGraphics graphics, UiTheme theme) {
        FriendShieldApp app = FriendShieldApp.get();
        int perPage = visibleFriendsPerPage();
        List<FriendRecord> filtered = app.friends().search(ctrl.searchQuery(), ctrl.scopeFilter());
        int totalPages = Math.max(1, (int) Math.ceil(filtered.size() / (double) perPage));
        int page = Math.min(ctrl.friendsPage(), totalPages - 1);
        int startIdx = page * perPage;
        int endIdx = Math.min(filtered.size(), startIdx + perPage);

        int rowStartY = contentTop + 70;
        if (filtered.isEmpty()) {
            String emptyMsg = app.friends().listAll().isEmpty()
                    ? "No friends added yet. Type an IGN or UUID above and press Enter."
                    : "No friends match the current search or scope filter.";
            graphics.drawCenteredString(font, emptyMsg, innerLeft + innerWidth / 2, rowStartY + 26, UiTheme.TEXT_SECONDARY);
        } else {
            for (int i = startIdx; i < endIdx; i++) {
                FriendRecord friend = filtered.get(i);
                int curY = rowStartY + (i - startIdx) * 44;

                PlayerSkin skin = ClientServerContextResolver.resolvePlayerSkin(this.minecraft, friend);
                PlayerFaceRenderer.draw(graphics, skin, innerLeft + 10, curY + 11, 16);

                int nameX = innerLeft + 32;
                int maxNameW = innerWidth - 235;
                String nameText = font.plainSubstrByWidth(friend.displayName(), maxNameW);
                graphics.drawString(font, nameText, nameX, curY + 6, UiTheme.TEXT_PRIMARY, true);

                int bx = nameX;
                int by = curY + 19;
                String idLabel;
                int idBg;
                int idFg;
                switch (friend.identity().kind()) {
                    case AUTHENTICATED_UUID -> {
                        idLabel = "Verified";
                        idBg = 0xFF064E3B;
                        idFg = 0xFF6EE7B7;
                    }
                    case OFFLINE_UUID -> {
                        idLabel = "Offline";
                        idBg = 0xFF78350F;
                        idFg = 0xFFFDE68A;
                    }
                    case USERNAME_FALLBACK -> {
                        idLabel = "Fallback";
                        idBg = 0xFF78350F;
                        idFg = 0xFFFDE68A;
                    }
                    default -> {
                        idLabel = "Pending";
                        idBg = 0xFF1E293B;
                        idFg = 0xFF94A3B8;
                    }
                }
                bx += UiWidgets.drawBadge(graphics, font, idLabel, bx, by, idBg, idFg) + 4;

                boolean isGlobal = friend.scope().type() == FriendScopeType.GLOBAL;
                bx += UiWidgets.drawBadge(
                        graphics, font,
                        isGlobal ? "Global" : "Server",
                        bx, by,
                        isGlobal ? theme.badgeBg() : 0xFF3B0764,
                        isGlobal ? theme.accentArgb() : 0xFFD8B4FE
                ) + 4;

                if (friend.settings().glowEnabled() || friend.settings().nameTagEnabled()) {
                    String vis = (friend.settings().glowEnabled() ? "Glow" : "")
                            + (friend.settings().glowEnabled() && friend.settings().nameTagEnabled() ? "+" : "")
                            + (friend.settings().nameTagEnabled() ? "Tag" : "");
                    UiWidgets.drawBadge(graphics, font, vis, bx, by, 0xFF162236, friend.settings().rgb());
                }
            }
        }

        int bottomY = panelTop + panelHeight - 30;
        graphics.drawString(font, "Page " + (page + 1) + "/" + totalPages, innerLeft + 58, bottomY + 6, UiTheme.TEXT_SECONDARY, false);

        if (ctrl.checkAndExpireToast()) {
            rebuildWidgets();
        }
        if (ctrl.isToastActive()) {
            int toastRight = ctrl.toastShowUndo() && app.friends().hasUndoableRemoval()
                    ? (innerLeft + innerWidth - 60)
                    : (innerLeft + innerWidth);
            int toastLeft = innerLeft + 174;
            int toastW = toastRight - toastLeft;
            if (toastW > 60) {
                int border = ctrl.toastIsError() ? UiTheme.DANGER_BORDER : UiTheme.SUCCESS_ON;
                int fg = ctrl.toastIsError() ? 0xFFFCA5A5 : 0xFF6EE7B7;
                UiWidgets.drawCard(graphics, toastLeft, bottomY, toastW, 20, 0xFF132033, border);
                graphics.drawString(font, font.plainSubstrByWidth(ctrl.toastMessage(), toastW - 12), toastLeft + 6, bottomY + 6, fg, false);
            }
        }
    }

    private void drawFriendSettingsCards(GuiGraphics graphics) {
        drawSectionCard(graphics, innerLeft, contentTop + 30, innerWidth, 132);
        drawSectionCard(graphics, innerLeft, contentTop + 170, innerWidth, 92);
    }

    private void drawFriendSettingsText(GuiGraphics graphics, UiTheme theme) {
        FriendRecord friend = FriendShieldApp.get().friends().getIndexSnapshot().findByRecordId(ctrl.selectedFriendId());
        if (friend == null) {
            return;
        }
        int headerFg = isCustomMode() ? theme.accentArgb() : 0xFFFFFFFF;
        PlayerSkin skin = ClientServerContextResolver.resolvePlayerSkin(this.minecraft, friend);
        PlayerFaceRenderer.draw(graphics, skin, innerLeft + 84, contentTop + 2, 16);
        graphics.drawString(font, friend.identity().primaryUsername(), innerLeft + 106, contentTop + 6, UiTheme.TEXT_PRIMARY, true);
        int nameW = font.width(friend.identity().primaryUsername());
        UiWidgets.drawBadge(graphics, font, friend.identity().kind().name(), innerLeft + 114 + nameW, contentTop + 4, theme.badgeBg(), headerFg);

        int card1Y = contentTop + 30;
        int lx = innerLeft + 12;
        graphics.drawString(font, "Friend Protection", lx, card1Y + 15, UiTheme.TEXT_PRIMARY, false);
        graphics.drawString(font, "Client Glow Outline", lx, card1Y + 39, UiTheme.TEXT_PRIMARY, false);
        graphics.drawString(font, "Custom Name Tag", lx, card1Y + 63, UiTheme.TEXT_PRIMARY, false);
        graphics.drawString(font, "Display Name", lx, card1Y + 83, UiTheme.TEXT_SECONDARY, false);
        graphics.drawString(font, "Tag Color", innerLeft + 216, card1Y + 83, UiTheme.TEXT_SECONDARY, false);

        int card2Y = contentTop + 170;
        graphics.drawString(font, "Server Scope & Bindings", lx, card2Y + 8, headerFg, false);
        String bindingsText = friend.scope().serverBindings().isEmpty()
                ? "Active bindings: (none)"
                : "Bindings (" + friend.scope().serverBindings().size() + "): " + String.join(", ", friend.scope().serverBindings());
        graphics.drawString(font, font.plainSubstrByWidth(bindingsText, innerWidth - 24), lx, card2Y + 72, UiTheme.TEXT_SECONDARY, false);

        drawGenericToast(graphics);
    }

    private void drawProtectionCards(GuiGraphics graphics) {
        int card1Y = contentTop;
        drawSectionCard(graphics, innerLeft, card1Y, innerWidth, 132);
        graphics.fill(innerLeft + 16, card1Y + 84, innerLeft + 18, card1Y + 105, UiTheme.BORDER_SUBTLE);
        graphics.fill(innerLeft + 18, card1Y + 103, innerLeft + 26, card1Y + 105, UiTheme.BORDER_SUBTLE);

        drawSectionCard(graphics, innerLeft, contentTop + 140, innerWidth, 92);
        drawSectionCard(graphics, innerLeft, contentTop + 240, innerWidth, 36);
    }

    private void drawProtectionText(GuiGraphics graphics, UiTheme theme) {
        GlobalSettings settings = FriendShieldApp.get().settings().snapshot();
        int lx = innerLeft + 12;
        int sectionFg = isCustomMode() ? theme.accentArgb() : 0xFFFFFFFF;

        int card1Y = contentTop;
        graphics.drawString(font, "Combat Protection", lx, card1Y + 9, sectionFg, false);

        graphics.drawString(font, "Melee Attack Protection", lx, card1Y + 26, UiTheme.TEXT_PRIMARY, false);
        graphics.drawString(font, "Blocks outgoing melee hits against friends", lx, card1Y + 37, UiTheme.TEXT_SECONDARY, false);

        graphics.drawString(font, "Projectile Launch Protection", lx, card1Y + 60, UiTheme.TEXT_PRIMARY, false);
        graphics.drawString(font, "Bow, Crossbow, Trident, Snowball, Egg, Wind Charge", lx, card1Y + 71, UiTheme.TEXT_SECONDARY, false);

        int childColor = settings.projectileProtectionEnabled() ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED;
        int childSub = settings.projectileProtectionEnabled() ? UiTheme.TEXT_SECONDARY : UiTheme.TEXT_MUTED;
        graphics.drawString(font, "Trajectory Prediction", lx + 16, card1Y + 94, childColor, false);
        graphics.drawString(font, "Bounded ballistic estimate at launch", lx + 16, card1Y + 105, childSub, false);

        int card2Y = contentTop + 140;
        graphics.drawString(font, "Feedback & HUD", lx, card2Y + 9, sectionFg, false);

        graphics.drawString(font, "Notifications", lx, card2Y + 26, UiTheme.TEXT_PRIMARY, false);
        graphics.drawString(font, "Show feedback when an attack on a friend is blocked", lx, card2Y + 37, UiTheme.TEXT_SECONDARY, false);

        int abColor = settings.blockedAttackNotificationEnabled() ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED;
        int abSub = settings.blockedAttackNotificationEnabled() ? UiTheme.TEXT_SECONDARY : UiTheme.TEXT_MUTED;
        graphics.drawString(font, "Blocked Attack Actionbar", lx, card2Y + 60, abColor, false);
        graphics.drawString(font, "Display combat notices in actionbar instead of chat", lx, card2Y + 71, abSub, false);

        int footY = contentTop + 240;
        graphics.drawString(font, "Out of scope: post-launch movement, TNT/crystals/beds/anchors, incoming hits.", lx, footY + 8, UiTheme.TEXT_SECONDARY, false);
        graphics.drawString(font, "Uncertain or unresolved friend identities always fail open.", lx, footY + 20, sectionFg, false);

        drawGenericToast(graphics);
    }

    private void drawProfilesCards(GuiGraphics graphics) {
        int colGap = 10;
        int colW = (innerWidth - colGap) / 2;
        drawSectionCard(graphics, innerLeft, contentTop, colW, 224);
        drawSectionCard(graphics, innerLeft + colW + colGap, contentTop, colW, 224);
        drawSectionCard(graphics, innerLeft + colW + colGap + 10, contentTop + 98, colW - 20, 86);
    }

    private void drawProfilesText(GuiGraphics graphics, UiTheme theme) {
        int colGap = 10;
        int colW = (innerWidth - colGap) / 2;
        int lx = innerLeft + 10;
        int rx = innerLeft + colW + colGap + 10;
        int cardY = contentTop;
        int sectionFg = isCustomMode() ? theme.accentArgb() : 0xFFFFFFFF;

        graphics.drawString(font, "Export Profile", lx, cardY + 9, sectionFg, false);
        graphics.drawString(font, "Profile Name", lx, cardY + 24, UiTheme.TEXT_SECONDARY, false);
        graphics.drawString(font, "File Name", lx, cardY + 60, UiTheme.TEXT_SECONDARY, false);
        graphics.drawString(font, "Include in Export", lx, cardY + 96, UiTheme.TEXT_SECONDARY, false);
        graphics.drawString(font, "Creates an independent .fhprofile copy.", lx, cardY + 136, UiTheme.TEXT_MUTED, false);

        graphics.drawString(font, "Import Profile", rx, cardY + 9, sectionFg, false);
        graphics.drawString(font, "Source File (imports/)", rx, cardY + 24, UiTheme.TEXT_SECONDARY, false);
        graphics.drawString(font, "Import Mode", rx, cardY + 60, UiTheme.TEXT_SECONDARY, false);

        int prevX = rx + 6;
        int prevY = cardY + 105;
        int prevW = colW - 32;
        ProfileImportPreview preview = ctrl.activePreview();
        if (preview != null) {
            ProfileDocument p = preview.profile();
            graphics.drawString(font, font.plainSubstrByWidth(p.profileName() + " (" + p.friends().size() + " friends)", prevW), prevX, prevY, UiTheme.TEXT_PRIMARY, false);
            String summary = "+" + preview.toAdd().size() + " add, "
                    + preview.unchanged().size() + " same, "
                    + preview.conflicts().size() + " conflict";
            graphics.drawString(font, font.plainSubstrByWidth(summary, prevW), prevX, prevY + 14, sectionFg, false);
            if (!preview.warnings().isEmpty()) {
                graphics.drawString(font, font.plainSubstrByWidth(preview.warnings().get(0), prevW), prevX, prevY + 28, 0xFFFDE68A, false);
            }
            if (!preview.conflicts().isEmpty()) {
                graphics.drawString(font, font.plainSubstrByWidth("Conflict policy: " + ctrl.mergePolicy(), prevW), prevX, prevY + 42, UiTheme.TEXT_SECONDARY, false);
            }
        } else {
            String hint = ctrl.importMode() == ImportMode.REPLACE
                    ? "Replace All overwrites local friends."
                    : "Click Preview to inspect changes.";
            graphics.drawString(font, font.plainSubstrByWidth(hint, prevW), prevX, prevY + 10, UiTheme.TEXT_SECONDARY, false);
            graphics.drawString(font, font.plainSubstrByWidth("A local backup is saved automatically.", prevW), prevX, prevY + 24, UiTheme.TEXT_MUTED, false);
        }

        int utilY = contentTop + 234;
        String lastExp = ctrl.lastExportedPath() != null ? ctrl.lastExportedPath().getFileName().toString() : "none yet";
        graphics.drawString(font, "Last export: " + lastExp, innerLeft, utilY + 6, UiTheme.TEXT_SECONDARY, false);

        drawGenericToast(graphics);
    }

    private void drawSettingsCards(GuiGraphics graphics) {
        drawSectionCard(graphics, innerLeft, contentTop, innerWidth, 58);
        drawSectionCard(graphics, innerLeft, contentTop + 64, innerWidth, 76);
        drawSectionCard(graphics, innerLeft, contentTop + 146, innerWidth, 96);
        drawSectionCard(graphics, innerLeft, contentTop + 248, innerWidth, 44);
    }

    private void drawSettingsText(GuiGraphics graphics, UiTheme theme) {
        int lx = innerLeft + 10;
        int sectionFg = isCustomMode() ? theme.accentArgb() : 0xFFFFFFFF;

        // Card 1: Appearance & Theme
        int card1Y = contentTop;
        graphics.drawString(font, "UI Mode", lx, card1Y + 13, UiTheme.TEXT_PRIMARY, false);
        int accLabelFg = isCustomMode() ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED;
        graphics.drawString(font, "Accent Color", lx, card1Y + 37, accLabelFg, false);

        // Card 2: Keybinds & Commands
        int card2Y = contentTop + 64;
        graphics.drawString(font, "Keybinds & Commands", lx, card2Y + 7, sectionFg, false);
        String cmdHint = "/friendshield or /fs";
        int cmdW = font.width(cmdHint) + 10;
        UiWidgets.drawBadge(graphics, font, cmdHint, innerLeft + innerWidth - 10 - cmdW, card2Y + 5, 0xFF162236, UiTheme.TEXT_SECONDARY);

        List<FriendShieldKeybinds.KeybindInfo> infos = FriendShieldKeybinds.describeKeybinds();
        for (int i = 0; i < infos.size(); i++) {
            FriendShieldKeybinds.KeybindInfo info = infos.get(i);
            int ry = card2Y + 20 + i * 10;
            graphics.drawString(font, info.actionName() + ": " + info.boundKey(), lx, ry, UiTheme.TEXT_SECONDARY, false);
        }

        // Card 3: Server Network Aliases
        int card3Y = contentTop + 146;
        graphics.drawString(font, "Server Network Aliases", lx, card3Y + 8, sectionFg, false);
        int aw = innerWidth - 20;
        int labelW = 92;
        int addrW = (aw - 54 - labelW - 18) / 2;
        graphics.drawString(font, "Network Label", lx, card3Y + 23, UiTheme.TEXT_SECONDARY, false);
        graphics.drawString(font, "Primary Address", lx + labelW + 6, card3Y + 23, UiTheme.TEXT_SECONDARY, false);
        graphics.drawString(font, "Linked Proxy Address", lx + labelW + 12 + addrW, card3Y + 23, UiTheme.TEXT_SECONDARY, false);

        List<ServerBindingProfile> profiles = FriendShieldApp.get().settings().snapshot().networkProfiles();
        int listY = card3Y + 62;
        if (profiles.isEmpty()) {
            graphics.drawString(font, "No custom network aliases configured.", lx, listY + 5, UiTheme.TEXT_MUTED, false);
        } else {
            ServerBindingProfile p = profiles.get(0);
            String text = p.label() + ": " + String.join(" <-> ", p.addresses());
            graphics.drawString(font, font.plainSubstrByWidth(text, aw - 64), lx, listY + 5, UiTheme.TEXT_PRIMARY, false);
        }

        // Card 4: System & Diagnostics
        int card4Y = contentTop + 248;
        graphics.drawString(font, "Diagnostic Notices", lx, card4Y + 9, UiTheme.TEXT_PRIMARY, false);
        graphics.drawString(font, "By " + FriendShieldConstants.AUTHOR + " \u2022 " + FriendShieldConstants.TEAM,
                lx, card4Y + 23, UiTheme.TEXT_MUTED, false);

        drawGenericToast(graphics);
    }

    private void drawGenericToast(GuiGraphics graphics) {
        ctrl.checkAndExpireToast();
        if (!ctrl.isToastActive()) {
            return;
        }
        int bottomY = panelTop + panelHeight - 22;
        int border = ctrl.toastIsError() ? UiTheme.DANGER_BORDER : UiTheme.SUCCESS_ON;
        int fg = ctrl.toastIsError() ? 0xFFFCA5A5 : 0xFF6EE7B7;
        UiWidgets.drawCard(graphics, innerLeft, bottomY, innerWidth, 16, 0xFF132033, border);
        graphics.drawString(font, font.plainSubstrByWidth(ctrl.toastMessage(), innerWidth - 12), innerLeft + 6, bottomY + 4, fg, false);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }

    private static final class QuickAddEditBox extends EditBox {
        private final Runnable onEnter;

        QuickAddEditBox(
                net.minecraft.client.gui.Font font,
                int x,
                int y,
                int width,
                int height,
                Component message,
                Runnable onEnter
        ) {
            super(font, x, y, width, height, message);
            this.onEnter = onEnter;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (this.isFocused() && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
                this.onEnter.run();
                return true;
            }
            return super.keyPressed(event);
        }
    }
}
