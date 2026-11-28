package com.pricedrop.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pricedrop.app.data.model.PricePoint
import com.pricedrop.app.domain.PriceParser
import com.pricedrop.app.ui.theme.PriceColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MiniSparkline(
  prices: List<Double>,
  isDrop: Boolean,
  modifier: Modifier = Modifier,
) {
  val lineColor = if (isDrop) PriceColor.drop else MaterialTheme.colorScheme.primary
  Canvas(modifier = modifier) {
    if (prices.size < 2) {
      val y = size.height / 2f
      drawLine(
        color = lineColor.copy(alpha = 0.45f),
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round,
      )
      return@Canvas
    }
    val min = prices.min()
    val max = prices.max()
    val range = (max - min).takeIf { it > 0.0001 } ?: 1.0
    val path = Path()
    prices.forEachIndexed { idx, p ->
      val x = (idx.toFloat() / (prices.size - 1).coerceAtLeast(1)) * size.width
      val normY = ((p - min) / range).toFloat()
      val y = size.height - (normY * (size.height * 0.78f) + size.height * 0.11f)
      if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
      path = path,
      color = lineColor,
      style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

@Composable
fun PriceHistoryChart(
  points: List<PricePoint>,
  targetPrice: Double?,
  currencySymbol: String,
  modifier: Modifier = Modifier,
  onPointScrubbed: ((PricePoint?) -> Unit)? = null,
) {
  val firstPrice = points.firstOrNull()?.price ?: 0.0
  val lastPrice = points.lastOrNull()?.price ?: 0.0
  val lineColor = if (points.size >= 2 && lastPrice > firstPrice) {
    PriceColor.rise
  } else {
    PriceColor.drop
  }
  val targetColor = PriceColor.target
  val gridColor = MaterialTheme.colorScheme.outlineVariant
  val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest

  var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
  var isScrubbing by remember { mutableStateOf(false) }
  val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

  Column(modifier = modifier) {
    if (points.isNotEmpty()) {
      val selected = points.getOrNull(selectedIndex) ?: points.last()
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = if (points.size >= 2 && lastPrice > firstPrice) {
            PriceColor.riseContainer
          } else {
            PriceColor.dropContainer
          },
          shape = CircleShape,
        ) {
          Text(
            text = PriceParser.formatPrice(selected.price, currencySymbol),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (points.size >= 2 && lastPrice > firstPrice) {
              PriceColor.onRiseContainer
            } else {
              PriceColor.onDropContainer
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
        Text(
          text = "${dateFormat.format(Date(selected.checkedAt))} · ${selected.source.name}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    val prices = points.map { it.price }
    val allValues = if (targetPrice != null) prices + targetPrice else prices
    val rawMin = allValues.minOrNull() ?: 0.0
    val rawMax = allValues.maxOrNull() ?: 100.0
    val span = (rawMax - rawMin).takeIf { it > 0.5 } ?: (rawMax * 0.08).coerceAtLeast(10.0)
    val minVal = rawMin - span * 0.12
    val maxVal = rawMax + span * 0.12
    val range = (maxVal - minVal).takeIf { it > 0.001 } ?: 1.0

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(200.dp)
        .pointerInput(points) {
          detectTapGestures { offset ->
            if (points.size > 1 && size.width > 0) {
              val ratio = (offset.x / size.width).coerceIn(0f, 1f)
              val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
              selectedIndex = idx
              onPointScrubbed?.invoke(points[idx])
            }
          }
        }
        .pointerInput(points) {
          detectHorizontalDragGestures(
            onDragStart = { offset ->
              isScrubbing = true
              if (points.size > 1 && size.width > 0) {
                val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                selectedIndex = idx
                onPointScrubbed?.invoke(points[idx])
              }
            },
            onDragEnd = {
              isScrubbing = false
              onPointScrubbed?.invoke(null)
            },
            onDragCancel = {
              isScrubbing = false
              onPointScrubbed?.invoke(null)
            },
            onHorizontalDrag = { change, _ ->
              change.consume()
              if (points.size > 1 && size.width > 0) {
                val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                selectedIndex = idx
                onPointScrubbed?.invoke(points[idx])
              }
            },
          )
        }
    ) {
      val w = size.width
      val h = size.height
      val padV = 14f
      val usableH = (h - padV * 2).coerceAtLeast(10f)

      val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f))
      for (step in 0..2) {
        val y = padV + (usableH * step / 2f)
        drawLine(
          color = gridColor.copy(alpha = 0.5f),
          start = Offset(0f, y),
          end = Offset(w, y),
          strokeWidth = 1.5f,
          pathEffect = dashEffect,
        )
      }

      if (targetPrice != null) {
        val targetY = padV + usableH - (((targetPrice - minVal) / range).toFloat() * usableH)
        drawLine(
          color = targetColor,
          start = Offset(0f, targetY),
          end = Offset(w, targetY),
          strokeWidth = 3f,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
        )
      }

      if (points.isEmpty()) return@Canvas

      val coords = points.mapIndexed { idx, pt ->
        val x = if (points.size == 1) w / 2f else (idx.toFloat() / (points.size - 1)) * w
        val y = padV + usableH - (((pt.price - minVal) / range).toFloat() * usableH)
        Offset(x, y)
      }

      if (coords.size >= 2) {
        val linePath = Path().apply {
          coords.forEachIndexed { idx, pos ->
            if (idx == 0) moveTo(pos.x, pos.y) else lineTo(pos.x, pos.y)
          }
        }
        val fillPath = Path().apply {
          addPath(linePath)
          lineTo(coords.last().x, h)
          lineTo(coords.first().x, h)
          close()
        }
        drawPath(
          path = fillPath,
          color = lineColor.copy(alpha = 0.12f),
        )
        drawPath(
          path = linePath,
          color = lineColor,
          style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }

      val activeCoord = coords.getOrNull(selectedIndex)
      if (activeCoord != null) {
        if (isScrubbing) {
          drawLine(
            color = lineColor.copy(alpha = 0.4f),
            start = Offset(activeCoord.x, padV),
            end = Offset(activeCoord.x, h),
            strokeWidth = 2f,
          )
        }
        drawCircle(
          color = lineColor.copy(alpha = 0.25f),
          radius = if (isScrubbing) 18f else 13f,
          center = activeCoord,
        )
        drawCircle(
          color = surfaceBg,
          radius = 8f,
          center = activeCoord,
        )
        drawCircle(
          color = lineColor,
          radius = 5.5f,
          center = activeCoord,
        )
      }
    }

    if (points.isNotEmpty()) {
      Spacer(Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Low ${PriceParser.formatPrice(prices.min(), currencySymbol)}",
          style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
          color = PriceColor.drop,
          fontWeight = FontWeight.SemiBold,
        )
        if (targetPrice != null) {
          Text(
            text = "Goal ${PriceParser.formatPrice(targetPrice, currencySymbol)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = targetColor,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Text(
          text = "High ${PriceParser.formatPrice(prices.max(), currencySymbol)}",
          style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontWeight = FontWeight.Medium,
        )
      }
    }
  }
}
