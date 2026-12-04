package com.kora.mobile.domain

import java.net.URLEncoder

/** One record type the Engine lists under a module. */
data class PageSource(
    val name: String,
    val resourceName: String,
    val label: String,
    val icon: String? = null,
    val isChild: Boolean = false,
    val sortOrder: Int? = null,
    val showInSidebar: Boolean = true,
    val isSetup: Boolean = false,
)

/** A module group from `/api/v1/system/navigation`. */
data class ModuleSource(
    val module: String,
    val label: String,
    val pages: List<PageSource>,
    val order: Int? = null,
    val icon: String? = null,
)

/** A configured screen: a navigation view or a page manifest. [layout] is the view type or the manifest layout. */
data class ScreenSource(
    val name: String,
    val label: String,
    val route: String,
    val layout: String,
    val module: String,
    val icon: String? = null,
    val status: String? = null,
    val purpose: String? = null,
)

/** Waiting approvals: the page size, with [more] when the inbox has another page. */
data class ApprovalCount(
    val count: Int,
    val more: Boolean,
) {
    val label: String get() = if (more) "$count+" else count.toString()
}

/** Everything the frame needs from the Engine, already decoded. */
data class NavigationInput(
    val modules: List<ModuleSource>,
    val views: List<ScreenSource> = emptyList(),
    val manifests: List<ScreenSource> = emptyList(),
    val isAdmin: Boolean = false,
    val supportsApprovals: Boolean = false,
    val approvals: ApprovalCount? = null,
)

enum class TabKind { Register, Approvals, Module }

/** A navigation-bar tab. [label] is null for approvals: the UI names it. [badge] is the waiting-approvals label. */
data class NavTab(
    val kind: TabKind,
    val label: String?,
    val route: String,
    val icon: String? = null,
    val badge: String? = null,
)

enum class GroupKind { Headless, Module, Settings }

data class MenuItem(
    val label: String,
    val route: String,
    val icon: String? = null,
)

/** A Menu section. [label] is null for headless and settings groups: the UI names them. */
data class MenuGroup(
    val kind: GroupKind,
    val label: String?,
    val items: List<MenuItem>,
    val icon: String? = null,
)

/** What the app frame draws: up to [MAX_TABS] tabs, the Menu and where a person starts. */
data class FrameModel(
    val tabs: List<NavTab>,
    val menu: List<MenuGroup>,
    val startRoute: String?,
    val approvals: ApprovalCount?,
    val isAdmin: Boolean,
) {
    /** True when the workspace publishes the request inbox: its tab is in the bar, or its count was read. */
    val offersApprovals: Boolean get() = approvals != null || tabs.any { it.kind == TabKind.Approvals }

    companion object {
        val EMPTY = FrameModel(emptyList(), emptyList(), null, null, false)
    }
}

/**
 * The rules of Studio's `sidebar-model.ts`, `module-navigation.ts` and `MobileBottomBar.tsx`, as pure functions.
 * One object holds the rules of one Studio model; its small private steps are tested through build().
 */
@Suppress("TooManyFunctions")
object NavigationModel {
    const val MAX_TABS = 4
    private const val MAX_REGISTER_TABS = 2
    const val APPROVALS_ROUTE = "/workspace/requests"

    /** True for the approvals inbox's own route: Studio's `/workspace/requests`, with or without a final slash. */
    fun isApprovalsRoute(route: String): Boolean = route.trimEnd('/') == APPROVALS_ROUTE

    fun build(input: NavigationInput): FrameModel {
        val modules = input.modules.sortedWith(moduleOrder)
        val settingsOnly = modules.filter(::isSettingsOnly)
        val work = modules - settingsOnly.toSet()
        val registers = registerEntries(input, work)
        val registerRoutes = registers.map { it.route }.toSet()
        val screens = input.manifests.filter { it.isDistinct() && workspaceRoute(it.route) !in registerRoutes }
        val entries = work.mapNotNull { m -> moduleGroup(m, registers, screens)?.let { m to it } }
        val groups = entries.map { it.second }
        val headless = screens.filter { s -> work.none { it.owns(s.module) } }.map { it.toItem() }
        val settings = settingsOnly.flatMap { m -> m.pages.filter { !it.isChild } }.map { it.toItem() }
        val menu =
            buildList {
                if (headless.isNotEmpty()) add(MenuGroup(GroupKind.Headless, null, headless))
                addAll(groups)
                if (settings.isNotEmpty()) add(MenuGroup(GroupKind.Settings, null, settings))
            }
        val approvals = input.approvals.takeIf { input.supportsApprovals }
        val tabs = tabs(registers, approvals, input.supportsApprovals, entries)
        return FrameModel(
            tabs,
            menu,
            tabs
                .firstOrNull()
                ?.takeIf {
                    it.kind == TabKind.Register
                }?.route,
            approvals,
            input.isAdmin,
        )
    }

    private fun tabs(
        registers: List<Register>,
        approvals: ApprovalCount?,
        supportsApprovals: Boolean,
        entries: List<Pair<ModuleSource, MenuGroup>>,
    ): List<NavTab> {
        val tabs =
            registers
                .take(MAX_REGISTER_TABS)
                .map {
                    NavTab(TabKind.Register, it.label, it.route, it.icon)
                }.toMutableList()
        if (supportsApprovals) {
            tabs +=
                NavTab(TabKind.Approvals, null, APPROVALS_ROUTE, badge = approvals?.takeIf { it.count > 0 }?.label)
        }
        val covered = registers.take(MAX_REGISTER_TABS).map { declaredKey(it.module) }.toSet()
        val registerRoutes = registers.map { it.route }.toSet()
        val moduleTabs =
            entries
                .asSequence()
                .filter { (module, _) -> declaredKey(module.module) !in covered }
                .mapNotNull { (_, group) ->
                    group.items
                        .firstOrNull { it.route !in registerRoutes }
                        ?.let { NavTab(TabKind.Module, group.label, it.route, group.icon) }
                }.take((MAX_TABS - tabs.size).coerceAtLeast(0))
        return (tabs + moduleTabs).take(MAX_TABS)
    }

    private fun moduleGroup(
        module: ModuleSource,
        registers: List<Register>,
        screens: List<ScreenSource>,
    ): MenuGroup? {
        val register = registers.firstOrNull { module.owns(it.module) }
        val pages =
            visiblePages(module).filter { page ->
                register == null ||
                    page.displayLabel().lowercase() != register.label.trim().lowercase()
            }
        val items =
            listOfNotNull(register?.let { MenuItem(it.label, it.route, it.icon) }) +
                pages.map { it.toItem() } + screens.filter { module.owns(it.module) }.map { it.toItem() }
        return items
            .takeIf {
                it.isNotEmpty()
            }?.let { MenuGroup(GroupKind.Module, displayLabel(module), it, normalizeIcon(module.icon)) }
    }

    private class Register(
        val label: String,
        val route: String,
        val module: String,
        val icon: String?,
    )

    private fun registerEntries(
        input: NavigationInput,
        work: List<ModuleSource>,
    ): List<Register> {
        val declared =
            (
                input.views.filter { it.layout == REGISTER } +
                    input.manifests.filter { it.layout == REGISTER && it.status != RETIRED }
            ).filter { it.module.isNotBlank() && it.route.isNotBlank() }
        val seen = mutableSetOf<String>()
        val ordered = work.mapNotNull { m -> declared.firstOrNull { m.owns(it.module) } } + declared
        return ordered
            .filter {
                seen.add(declaredKey(it.module))
            }.map { Register(it.screenLabel(), workspaceRoute(it.route), it.module, normalizeIcon(it.icon)) }
    }

    private fun ModuleSource.owns(declared: String): Boolean =
        declared.isNotBlank() &&
            listOf(module, label).filter { it.isNotBlank() }.any { declaredKey(it) == declaredKey(declared) }

    private fun isSettingsOnly(module: ModuleSource): Boolean {
        val records = module.pages.filter { !it.isChild }
        return records.isNotEmpty() && records.all { it.isSettings() }
    }

    private fun visiblePages(module: ModuleSource): List<PageSource> =
        module.pages.filter { !it.isChild && it.showInSidebar && !it.isSetup && !it.isSettings() }.sortedWith(pageOrder)

    private fun PageSource.isSettings() = SETTINGS_SUFFIX.containsMatchIn(displayLabel().trim())

    private fun PageSource.displayLabel() = label.trim().ifEmpty { humanize(name) }

    private fun PageSource.toItem() =
        MenuItem(
            displayLabel(),
            recordRoute(
                resourceName.ifBlank {
                    name
                },
            ),
            normalizeIcon(icon),
        )

    private fun ScreenSource.toItem() = MenuItem(screenLabel(), workspaceRoute(route), normalizeIcon(icon))

    private fun ScreenSource.isDistinct() = status != RETIRED && purpose != "record_list" && purpose != "table_view"

    /** A label that is not just the screen's identifier; otherwise the last route segment, humanized. */
    private fun ScreenSource.screenLabel(): String {
        val value = label.trim()
        if (value.isNotEmpty() && value != name.trim() && !IDENTIFIER.matches(value)) return value
        return humanize(route.split('/').filter(String::isNotBlank).lastOrNull() ?: value.ifEmpty { name.trim() })
    }

    private fun displayLabel(module: ModuleSource) = humanize(module.label.ifBlank { module.module })

    private fun recordRoute(resource: String) = "/workspace/" + URLEncoder.encode(resource, "UTF-8").replace("+", "%20")

    fun workspaceRoute(route: String): String {
        val path =
            if (route.startsWith("/workspace")) {
                route
            } else {
                "/workspace" +
                    (if (route.startsWith("/")) route else "/$route")
            }
        return path.trimEnd('/').ifEmpty { "/workspace" }
    }

    /**
     * The route a page manifest is stored under: the navigation route without its `/s/<site>` and `/workspace`
     * prefixes, with a leading slash (`/workspace/sell` becomes `/sell`), as Studio asks for it.
     */
    fun manifestRoute(route: String): String {
        val path = route.trim().substringBefore('?').substringBefore('#')
        val withoutSite = path.replace(SITE_PREFIX, "")
        val withoutWorkspace = withoutSite.replace(WORKSPACE_PREFIX, "")
        return "/" + withoutWorkspace.trim('/')
    }

    /** Engine icon names arrive in any case; the UI maps the kebab-case form to a symbol. */
    private fun normalizeIcon(icon: String?): String? =
        icon
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.replace(Regex("([a-z0-9])([A-Z])"), "$1-$2")
            ?.replace(Regex("[_\\s]+"), "-")
            ?.lowercase()

    /** "Sales" and "tenant.sales" name the same module: compare by the bare, lower-case name. */
    private fun declaredKey(value: String) =
        value
            .removePrefix("tenant.")
            .removePrefix("Tenant.")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "")

    /** Turns generated identifiers into readable labels: "work_order" and "WorkOrder" become "Work Order". */
    fun humanize(value: String): String =
        value
            .trim()
            .replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1 $2")
            .replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
            .replace(Regex("[_-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("\\b\\w")) { it.value.uppercase() }
            .replace(Regex("\\b(api|sku)\\b", RegexOption.IGNORE_CASE)) { it.value.uppercase() }

    private val moduleOrder =
        Comparator<ModuleSource> { a, b ->
            val byOrder =
                when {
                    a.order != null && b.order != null -> a.order.compareTo(b.order)
                    a.order != null -> -1
                    b.order != null -> 1
                    else -> 0
                }
            if (byOrder != 0) {
                byOrder
            } else {
                displayLabel(a).compareTo(displayLabel(b), ignoreCase = true).takeIf { it != 0 }
                    ?: a.module.compareTo(b.module)
            }
        }

    private val pageOrder =
        Comparator<PageSource> { a, b ->
            when {
                a.sortOrder != null && b.sortOrder != null -> a.sortOrder.compareTo(b.sortOrder)
                a.sortOrder != null -> -1
                b.sortOrder != null -> 1
                else -> 0
            }
        }

    private const val REGISTER = "register"
    private const val RETIRED = "retired"
    private val SETTINGS_SUFFIX = Regex("\\bsettings$", RegexOption.IGNORE_CASE)
    private val IDENTIFIER = Regex("^[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val SITE_PREFIX = Regex("^/s/[^/]+(?=/|$)")
    private val WORKSPACE_PREFIX = Regex("^/workspace(?=/|$)")
}
