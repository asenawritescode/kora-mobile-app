package com.kora.mobile.feature.records.form

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaImageTexts

/** The words of the image field from `strings_records_image.xml`, for the form's image slot. */
@Composable
fun imageFieldTexts(): ZanaImageTexts =
    ZanaImageTexts(
        choose = stringResource(R.string.image_choose),
        takePhoto = stringResource(R.string.image_take),
        replace = stringResource(R.string.image_replace),
        remove = stringResource(R.string.image_remove),
        retry = stringResource(R.string.image_retry),
        uploading = stringResource(R.string.image_uploading),
        failedTitle = stringResource(R.string.image_failed_title),
        offlineTitle = stringResource(R.string.image_offline_title),
        offlineMessage = stringResource(R.string.image_offline_message),
        imageDescription = stringResource(R.string.image_description),
    )
