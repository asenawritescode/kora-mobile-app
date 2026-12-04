package com.kora.mobile.feature.records.form

import androidx.compose.runtime.Composable
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.domain.model.FieldSchema

/** Stands in for the form page's field editor: every child field is a text box that reports what is typed. */
internal val testFieldEditor: ChildFieldEditor = { field, value, onChange, problem ->
    TestTextEditor(field, value, onChange, problem)
}

@Composable
private fun TestTextEditor(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    problem: String?,
) {
    ZanaTextField(
        value = value?.toString().orEmpty(),
        onValueChange = { onChange(it) },
        label = field.label,
        marker = if (field.reqd) ZanaFieldMarker.Required else ZanaFieldMarker.Optional,
        error = problem,
    )
}
