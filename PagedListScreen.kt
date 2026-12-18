package com.example.autoiptv.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template

/** Lista paginada que respeta el límite de elementos que impone el coche. */
class PagedListScreen(
    ctx: CarContext,
    private val screenTitle: String,
    private val isRoot: Boolean,
    private val provider: () -> List<Entry>,
    private val emptyMessage: String = "Nada que mostrar"
) : Screen(ctx) {

    data class Entry(
        val title: String,
        val subtitle: String? = null,
        val browsable: Boolean = false,
        val onClick: () -> Unit
    )

    private var page = 0

    override fun onGetTemplate(): Template {
        val limit = carContext.getCarService(ConstraintManager::class.java)
            .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
        val size = (limit - 2).coerceAtLeast(5)
        val entries = provider()
        val maxPage = if (entries.isEmpty()) 0 else (entries.size - 1) / size
        if (page > maxPage) page = maxPage
        val from = page * size
        val slice = entries.drop(from).take(size)

        val items = ItemList.Builder()
        if (slice.isEmpty()) items.setNoItemsMessage(emptyMessage)
        if (page > 0) {
            items.addItem(Row.Builder().setTitle("◀ Anteriores").setOnClickListener {
                page--; invalidate()
            }.build())
        }
        for (e in slice) {
            val row = Row.Builder().setTitle(e.title.ifBlank { "Canal" })
            e.subtitle?.let { row.addText(it) }
            row.setBrowsable(e.browsable)
            row.setOnClickListener { e.onClick() }
            items.addItem(row.build())
        }
        if (page < maxPage) {
            items.addItem(Row.Builder().setTitle("Siguientes ▶").setOnClickListener {
                page++; invalidate()
            }.build())
        }

        val title = if (maxPage > 0) "$screenTitle (${page + 1}/${maxPage + 1})" else screenTitle
        return ListTemplate.Builder()
            .setTitle(title)
            .setHeaderAction(if (isRoot) Action.APP_ICON else Action.BACK)
            .setSingleList(items.build())
            .build()
    }
}
