package com.rootlocalghost.rook.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rootlocalghost.rook.R

@Composable
fun RookBrandMark(
    useDynamicColor: Boolean,
    modifier: Modifier = Modifier,
    contentDescription: String? = "Rook! logo"
) {
    val useMaterialYou = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    if (!useMaterialYou) {
        Image(
            painter = painterResource(R.drawable.ic_rook_logo),
            contentDescription = contentDescription,
            modifier = modifier
        )
        return
    }

    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24))
            .background(colors.primaryContainer)
            .semantics {
                contentDescription?.let { this.contentDescription = it }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_rook_mark),
            contentDescription = null,
            tint = colors.onPrimaryContainer,
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp)
        )
        Icon(
            painter = painterResource(R.drawable.ic_rook_exclamation),
            contentDescription = null,
            tint = colors.primaryContainer,
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp)
        )
    }
}
