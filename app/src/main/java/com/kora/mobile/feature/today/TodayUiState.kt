package com.kora.mobile.feature.today

import com.kora.mobile.data.AttentionItem
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.GroupKind
import com.kora.mobile.domain.TabKind

/**
 * One section of the Today page. [Hidden] means the Engine gives this person nothing for it (no data or no
 * capability): the page leaves it out. A failed section never blanks the others.
 */
sealed interface SectionState<out T> {
    data object Hidden : SectionState<Nothing>

    data object Loading : SectionState<Nothing>

    data object Empty : SectionState<Nothing>

    data object Failed : SectionState<Nothing>

    /** [more] is true when there are further entries than [items] show. */
    data class Items<T>(
        val items: List<T>,
        val more: Boolean = false,
    ) : SectionState<T>
}

/** A shortcut to one of the person's pages. [isRegister] marks a till-style page, which opens full screen. */
data class QuickAction(
    val label: String,
    val route: String,
    val icon: String?,
    val isRegister: Boolean,
)

/** A module group of the Menu. [pageCount] pages open in the Menu under [label]. */
data class AppEntry(
    val label: String,
    val icon: String?,
    val pageCount: Int,
)

/** Everything the Today page draws. [welcomeName] is null when the Engine names no one: the page says "Welcome". */
data class TodayUiState(
    val welcomeName: String? = null,
    val attention: SectionState<AttentionItem> = SectionState.Loading,
    val quickActions: SectionState<QuickAction> = SectionState.Loading,
    val apps: SectionState<AppEntry> = SectionState.Loading,
    val showingSavedCopy: Boolean = false,
) {
    /** True when the navigation loaded, gives this person no page, and no task section applies. */
    val isEmptyWorkspace: Boolean
        get() =
            quickActions == SectionState.Hidden && apps == SectionState.Hidden && attention == SectionState.Hidden
}

/** Builds the page sections from the person's [FrameModel]; reads only the model, never a name. */
object TodaySections {
    /** Studio's `maxQuickActions`. */
    const val MAX_QUICK_ACTIONS = 6

    /** Till-style pages first, then the other pages in Menu order; settings are not shortcuts. */
    fun quickActions(frame: FrameModel): SectionState<QuickAction> {
        val registers = frame.tabs.mapNotNull { tab -> tab.route.takeIf { tab.kind == TabKind.Register } }.toSet()
        val items =
            frame.menu
                .filter { it.kind != GroupKind.Settings }
                .flatMap { it.items }
                .distinctBy { it.route }
                .map { QuickAction(it.label, it.route, it.icon, it.route in registers) }
        val ordered = items.filter { it.isRegister } + items.filterNot { it.isRegister }
        return if (ordered.isEmpty()) {
            SectionState.Hidden
        } else {
            SectionState.Items(ordered.take(MAX_QUICK_ACTIONS), more = ordered.size > MAX_QUICK_ACTIONS)
        }
    }

    fun apps(frame: FrameModel): SectionState<AppEntry> {
        val entries =
            frame.menu
                .filter { it.kind == GroupKind.Module && !it.label.isNullOrBlank() }
                .map { AppEntry(it.label.orEmpty(), it.icon, it.items.size) }
        return if (entries.isEmpty()) SectionState.Hidden else SectionState.Items(entries)
    }
}
