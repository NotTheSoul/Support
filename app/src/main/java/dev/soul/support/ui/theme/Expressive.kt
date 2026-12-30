package dev.soul.support.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Centralized Material 3 Expressive motion physics, shapes, and layout spacing tokens.
 */
object ExpressiveMotion {
    val spatialSpring = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow,
    )
    val dpSpatialSpring = spring<Dp>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow,
    )
    val snappySpring = spring<Float>(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessMedium,
    )
    val colorSpring = spring<Color>(
        dampingRatio = 1f,
        stiffness = Spring.StiffnessMedium,
    )
}

object ExpressiveDimens {
    val GroupGap: Dp = 2.5.dp
    val SectionGap: Dp = 14.dp
    val ScreenHorizontalPadding: Dp = 14.dp
    val GroupOuterRadius: Dp = 22.dp
    val GroupInnerRadius: Dp = 6.dp
    val HeroRadius: Dp = 26.dp
    val ControlHeight: Dp = 50.dp
    val ChipInnerRadius: Dp = 8.dp
}

private val EXPRESSIVE_WS_REGEX = Regex("""\s+""")

/**
 * Signature Material 3 Expressive scalloped cookie shape drawn via smooth quadratic/cubic arcs.
 * Fast, stateless, and cached safely via Compose Shape contract.
 */
class ScallopedCookieShape(
    private val lobes: Int = 10,
    private val depthFraction: Float = 0.085f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val maxR = minOf(w, h) / 2f
        val innerR = maxR * (1f - depthFraction * 2f)
        val steps = lobes * 2
        val angleStep = (2.0 * PI) / steps
        val path = Path()

        // Smooth sinusoidal cookie curve sampled using midpoint quadratic segments for crisp vector anti-aliasing
        val samples = lobes * 6
        val ptsX = FloatArray(samples)
        val ptsY = FloatArray(samples)
        for (i in 0 until samples) {
            val theta = (2.0 * PI * i) / samples - PI / 2.0
            val wave = (cos(theta * lobes) + 1.0) * 0.5
            val r = innerR + (maxR - innerR) * wave.toFloat()
            ptsX[i] = cx + r * cos(theta).toFloat()
            ptsY[i] = cy + r * sin(theta).toFloat()
        }
        val startX = (ptsX[samples - 1] + ptsX[0]) * 0.5f
        val startY = (ptsY[samples - 1] + ptsY[0]) * 0.5f
        path.moveTo(startX, startY)
        for (i in 0 until samples) {
            val next = (i + 1) % samples
            val midX = (ptsX[i] + ptsX[next]) * 0.5f
            val midY = (ptsY[i] + ptsY[next]) * 0.5f
            path.quadraticTo(ptsX[i], ptsY[i], midX, midY)
        }
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is ScallopedCookieShape && other.lobes == lobes && other.depthFraction == depthFraction

    override fun hashCode(): Int = 31 * lobes + depthFraction.hashCode()
}

val DefaultCookieShape = ScallopedCookieShape(lobes = 10, depthFraction = 0.08f)
val HeroCookieShape = ScallopedCookieShape(lobes = 11, depthFraction = 0.085f)

/**
 * Nested rounded corner helper for Material 3 Expressive grouped/segmented card stacks.
 */
fun expressiveGroupShape(
    index: Int,
    count: Int,
    outerRadius: Dp = ExpressiveDimens.GroupOuterRadius,
    innerRadius: Dp = ExpressiveDimens.GroupInnerRadius,
): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(outerRadius)
    val isFirst = index == 0
    val isLast = index == count - 1
    return RoundedCornerShape(
        topStart = if (isFirst) outerRadius else innerRadius,
        topEnd = if (isFirst) outerRadius else innerRadius,
        bottomStart = if (isLast) outerRadius else innerRadius,
        bottomEnd = if (isLast) outerRadius else innerRadius,
    )
}

/**
 * Tactile spring scale press feedback for primary buttons, hero cards, and expressive controls.
 */
fun Modifier.expressivePressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = ExpressiveMotion.snappySpring,
        label = "press_scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun ScallopIconBadge(
    icon: ImageVector,
    backgroundColor: Color,
    iconTint: Color,
    sizeDp: Dp = 76.dp,
    iconSizeDp: Dp = 36.dp,
    shape: Shape = HeroCookieShape,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(shape)
            .background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSizeDp),
        )
    }
}

@Composable
fun ScallopInitialsBadge(
    name: String,
    backgroundColor: Color,
    contentColor: Color,
    sizeDp: Dp = 44.dp,
    showStatusDot: Boolean = false,
    statusDotColor: Color = Color(0xFF5AD19A),
    dotBorderColor: Color = MaterialTheme.colorScheme.background,
    modifier: Modifier = Modifier,
) {
    val initials = remember(name) {
        val parts = name.trim().split(EXPRESSIVE_WS_REGEX).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
            parts.size == 1 -> parts[0].take(2)
            else -> "ST"
        }.uppercase()
    }
    Box(modifier = modifier.size(sizeDp)) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(DefaultCookieShape)
                .background(backgroundColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = (sizeDp.value * 0.34f).sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = contentColor,
                maxLines = 1,
            )
        }
        if (showStatusDot) {
            val dotSize = (sizeDp.value * 0.28f).coerceIn(10f, 15f).dp
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(dotBorderColor)
                    .padding(1.8.dp)
                    .clip(CircleShape)
                    .background(statusDotColor),
            )
        }
    }
}

@Composable
fun ExpressiveIconCircle(
    icon: ImageVector,
    backgroundColor: Color,
    iconTint: Color,
    sizeDp: Dp = 38.dp,
    iconSizeDp: Dp = 19.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSizeDp),
        )
    }
}

/**
 * Material 3 Expressive connected segmented button group with spring-morphed pill selection.
 */
@Composable
fun <T> ExpressiveConnectedToggle(
    items: List<T>,
    selectedItem: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    showCheckmark: Boolean = true,
    testTagPrefix: String? = null,
) {
    val count = items.size
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = item == selectedItem
            val isFirst = index == 0
            val isLast = index == count - 1
            val outerCorner = 24.dp
            val innerTarget = if (isSelected) 24.dp else 8.dp
            val topStart by animateDpAsState(if (isFirst || isSelected) outerCorner else innerTarget, ExpressiveMotion.dpSpatialSpring, label = "ts")
            val topEnd by animateDpAsState(if (isLast || isSelected) outerCorner else innerTarget, ExpressiveMotion.dpSpatialSpring, label = "te")
            val bottomStart by animateDpAsState(if (isFirst || isSelected) outerCorner else innerTarget, ExpressiveMotion.dpSpatialSpring, label = "bs")
            val bottomEnd by animateDpAsState(if (isLast || isSelected) outerCorner else innerTarget, ExpressiveMotion.dpSpatialSpring, label = "be")

            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else SupportTheme.colors.surfaceAlt,
                animationSpec = ExpressiveMotion.colorSpring,
                label = "seg_bg",
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                animationSpec = ExpressiveMotion.colorSpring,
                label = "seg_fg",
            )
            val shape = RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .background(bgColor)
                    .semantics { selected = isSelected }
                    .clickable(role = Role.RadioButton) { onSelect(item) }
                    .let { m -> if (testTagPrefix != null) m.testTag("${testTagPrefix}_$index") else m }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (isSelected && showCheckmark) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = label(item),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
