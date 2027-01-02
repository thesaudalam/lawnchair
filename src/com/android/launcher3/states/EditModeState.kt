/*
 * Copyright (C) 2023 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.launcher3.states

import android.content.Context
import android.view.View
import com.android.launcher3.Flags.enableScalingRevealHomeAnimation
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.logging.StatsLogManager
import com.android.launcher3.views.ActivityContext
import kotlin.math.min

/** Definition for Edit Mode state used for home gardening multi-select */
class EditModeState(id: Int) : LauncherState(id, StatsLogManager.LAUNCHER_STATE_HOME, STATE_FLAGS) {

    companion object {
        const val DEPTH_15_PERCENT = 0.15f

        private val STATE_FLAGS =
            (FLAG_MULTI_PAGE or
                FLAG_WORKSPACE_INACCESSIBLE or
                FLAG_DISABLE_RESTORE or
                FLAG_WORKSPACE_ICONS_CAN_BE_DRAGGED or
                FLAG_WORKSPACE_HAS_BACKGROUNDS)

        private fun getEditModePageStripHeightPx(launcher: Launcher): Int =
            launcher.resources.getDimensionPixelSize(R.dimen.edit_mode_page_strip_height)

        private fun getEditModeWorkspaceVerticalBounds(launcher: Launcher): Pair<Float, Float> {
            val grid = launcher.deviceProfile
            // LC: extra space so that the Done button doesn't cover the page.
            val doneSpace = 56 * launcher.resources.displayMetrics.density
            val top = grid.getInsets().top + grid.workspacePadding.top + doneSpace

            // LC: the page runs down to just above the round buttons.
            val buttonsSpace = 148 * launcher.resources.displayMetrics.density
            val bottom = launcher.dragLayer.height - grid.getInsets().bottom - buttonsSpace
            return top to bottom
        }

        private fun getEditModeWorkspaceScale(
            launcher: Launcher,
            top: Float,
            bottom: Float,
        ): Float {
            val grid = launcher.deviceProfile
            var scale = (bottom - top) / grid.cellLayoutHeight.toFloat()
            scale = min(scale, 1f)

            val workspaceWidth = grid.deviceProperties.availableWidthPx
            val scaledWorkspaceWidth = workspaceWidth * scale
            // LC: a big page, with only a sliver of the next one showing.
            val sideSpace = 24 * launcher.resources.displayMetrics.density
            val maxAvailableWidth = workspaceWidth - (2 * sideSpace)
            if (scaledWorkspaceWidth > maxAvailableWidth) {
                scale *= maxAvailableWidth / scaledWorkspaceWidth
            }
            return scale
        }

        private fun getEditModeWorkspaceScaleAndTranslation(
            launcher: Launcher,
        ): ScaleAndTranslation {
            val ws = launcher.workspace
            if (ws.childCount == 0) {
                return ScaleAndTranslation(1f, 0f, 0f)
            }

            val (top, bottom) = getEditModeWorkspaceVerticalBounds(launcher)
            val scale = getEditModeWorkspaceScale(launcher, top, bottom)

            val halfHeight = ws.height / 2f
            val myCenter = ws.top + halfHeight
            val cellTopFromCenter = halfHeight - ws.getChildAt(0).top
            val actualCellTop = myCenter - cellTopFromCenter * scale
            val pageHeight = launcher.deviceProfile.cellLayoutHeight * scale
val pageTop = (bottom - pageHeight).coerceAtLeast(top)
return ScaleAndTranslation(scale, 0f, pageTop - actualCellTop)
        }
    }

    override fun getTransitionDuration(context: ActivityContext, isToState: Boolean) = 300

    override fun <T> getDepthUnchecked(context: T): Float where T : Context?, T : ActivityContext? {
        if (enableScalingRevealHomeAnimation()) {
            return DEPTH_15_PERCENT
        } else {
            return 0.5f
        }
    }

    override fun getWorkspaceScaleAndTranslation(launcher: Launcher): ScaleAndTranslation =
        getEditModeWorkspaceScaleAndTranslation(launcher)

    // LC: the hotseat is hidden here, and the page dots move with its translation.
    override fun getHotseatScaleAndTranslation(launcher: Launcher): ScaleAndTranslation {
        val dots = launcher.workspace.pageIndicator as View
        val density = launcher.resources.displayMetrics.density
        val target = launcher.dragLayer.height - launcher.deviceProfile.getInsets().bottom - 124 * density
        val offset = target - (dots.top + dots.height / 2f)
        return ScaleAndTranslation(1f, 0f, offset)
    }

    override fun getWorkspaceBackgroundAlpha(launcher: Launcher): Float {
        return 0f
    }

    override fun onLeavingState(launcher: Launcher?, toState: LauncherState?) {
        // cleanup any changes to workspace
    }
}
