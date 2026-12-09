package com.uom.vvdmc.ntsc.pdf

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.uom.vvdmc.ntsc.R
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.LetterHeadConfig
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.util.CsvAndBackupHelper
import com.uom.vvdmc.ntsc.util.IndianNumberToWordsHelper
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import com.uom.vvdmc.ntsc.util.LetterHeadPreferences
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object PdfGenerator {

    private fun getBookmanRegular(context: Context): Typeface {
        return try {
            ResourcesCompat.getFont(context, R.font.bookman_old_style) ?: Typeface.SERIF
        } catch (_: Exception) {
            Typeface.SERIF
        }
    }

    private fun getBookmanBold(context: Context): Typeface {
        return try {
            ResourcesCompat.getFont(context, R.font.bookman_old_style_bold) ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
        } catch (_: Exception) {
            Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }

    /**
     * Renders a single page of Daily Attendance sheet onto the provided canvas.
     */
    fun renderAttendancePage(
        canvas: Canvas,
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>,
        pageIndex: Int,
        totalPages: Int,
        rowsPerPage: Int = 7
    ) {
        val bookmanReg = getBookmanRegular(context)
        val bookmanBld = getBookmanBold(context)

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val thickBorderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }

        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = bookmanReg
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 15f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val dayHeaderPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 8.5f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val sundayHeaderPaint = Paint().apply {
            color = Color.rgb(192, 57, 43)
            textSize = 8.5f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val leftMargin = 16f
        val rightMargin = 826f
        val tableTop = 26f
        val titleHeight = 28f
        val headerHeight = 32f
        val rowBlockHeight = 56f
        val subRowHeight = 14f

        val startIdx = pageIndex * rowsPerPage
        val endIdx = minOf(startIdx + rowsPerPage, entries.size)
        val pageEntries = if (startIdx < entries.size) entries.subList(startIdx, endIdx) else emptyList()

        // Outer Title Box
        val titleBottom = tableTop + titleHeight
        canvas.drawRect(leftMargin, tableTop, rightMargin, titleBottom, thickBorderPaint)

        val displayTitle = session.title.ifEmpty { "DAILY ATTENDANCE FOR THE MONTH OF ${session.monthYear.uppercase()}" }
        canvas.drawText(
            displayTitle,
            (leftMargin + rightMargin) / 2f,
            tableTop + 19f,
            titlePaint
        )

        // Table Columns
        val colSrWidth = 40f
        val colNameWidth = 170f
        val colSubWidth = 60f
        val colPresentWidth = 70f

        val dateCols = if (session.dateColumns.isNotEmpty()) session.dateColumns else listOf("26", "27", "28", "29", "30", "31", "01")
        val totalDateColsWidth = (rightMargin - leftMargin) - (colSrWidth + colNameWidth + colSubWidth + colPresentWidth)
        val singleDateColWidth = totalDateColsWidth / dateCols.size.coerceAtLeast(1)

        val x0 = leftMargin
        val x1 = x0 + colSrWidth
        val x2 = x1 + colNameWidth
        val x3 = x2 + colSubWidth
        val dateXList = mutableListOf<Float>()
        var curX = x3
        repeat(dateCols.size) {
            dateXList.add(curX)
            curX += singleDateColWidth
        }
        val xLast = rightMargin - colPresentWidth
        val xEnd = rightMargin

        // Table Header
        val headerTop = titleBottom
        val headerBottom = headerTop + headerHeight

        canvas.drawRect(leftMargin, headerTop, rightMargin, headerBottom, thickBorderPaint)

        canvas.drawLine(x1, headerTop, x1, headerBottom, borderPaint)
        canvas.drawLine(x2, headerTop, x2, headerBottom, borderPaint)
        canvas.drawLine(x3, headerTop, x3, headerBottom, borderPaint)
        for (dx in dateXList) {
            canvas.drawLine(dx, headerTop, dx, headerBottom, borderPaint)
        }
        canvas.drawLine(xLast, headerTop, xLast, headerBottom, borderPaint)

        boldPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Sr. No", (x0 + x1) / 2f, headerTop + 20f, boldPaint)
        canvas.drawText("Name", (x1 + x2) / 2f, headerTop + 20f, boldPaint)

        for (i in dateCols.indices) {
            val dxStart = dateXList[i]
            val dxEnd = if (i + 1 < dateCols.size) dateXList[i + 1] else xLast
            val colCenter = (dxStart + dxEnd) / 2f
            val dText = dateCols[i]
            val dayText = if (i < session.dayNames.size) session.dayNames[i] else ""
            val isSunday = dText == session.sundayDate || dayText.equals("SUN", ignoreCase = true) || dText.equals("SUNDAY", ignoreCase = true)
            val isHoliday = !isSunday && session.holidayDates.contains(dText)
            val isOffDay = isSunday || isHoliday

            boldPaint.textSize = 10f
            canvas.drawText(dText, colCenter, headerTop + 14f, boldPaint)

            if (dayText.isNotEmpty()) {
                val p = if (isOffDay) sundayHeaderPaint else dayHeaderPaint
                canvas.drawText(dayText, colCenter, headerTop + 25f, p)
            }
        }

        boldPaint.textSize = 8.5f
        canvas.drawText("No. of Days", (xLast + xEnd) / 2f, headerTop + 13f, boldPaint)
        canvas.drawText("Present", (xLast + xEnd) / 2f, headerTop + 24f, boldPaint)
        boldPaint.textSize = 11.5f

        val specialCols = linkedMapOf<Int, String>()
        for (i in dateCols.indices) {
            val dText = dateCols[i]
            val dayText = if (i < session.dayNames.size) session.dayNames[i] else ""
            val isSunday = dText == session.sundayDate || dayText.equals("SUN", ignoreCase = true) || dText.equals("SUNDAY", ignoreCase = true)
            val isHoliday = !isSunday && session.holidayDates.contains(dText)
            if (isSunday) {
                specialCols[i] = "SUNDAY"
            } else if (isHoliday) {
                specialCols[i] = "HOLIDAY"
            }
        }

        fun drawHorizontalLineSkippingSpecialCols(y: Float, startX: Float, endX: Float) {
            if (specialCols.isEmpty()) {
                canvas.drawLine(startX, y, endX, y, borderPaint)
                return
            }
            if (startX < x3) {
                canvas.drawLine(startX, y, minOf(x3, endX), y, borderPaint)
            }
            for (i in dateCols.indices) {
                if (i !in specialCols) {
                    val colStart = maxOf(dateXList[i], startX)
                    val colEnd = minOf(if (i + 1 < dateCols.size) dateXList[i + 1] else xLast, endX)
                    if (colEnd > colStart) {
                        canvas.drawLine(colStart, y, colEnd, y, borderPaint)
                    }
                }
            }
            if (endX > xLast) {
                canvas.drawLine(maxOf(xLast, startX), y, endX, y, borderPaint)
            }
        }

        var currentY = headerBottom
        val tableRowsTop = headerBottom

        for (rowIndex in pageEntries.indices) {
            val entry = pageEntries[rowIndex]
            val rowTop = currentY
            val rowBottom = rowTop + rowBlockHeight

            drawHorizontalLineSkippingSpecialCols(rowBottom, leftMargin, rightMargin)

            canvas.drawLine(x1, rowTop, x1, rowBottom, borderPaint)
            canvas.drawLine(x2, rowTop, x2, rowBottom, borderPaint)
            canvas.drawLine(x3, rowTop, x3, rowBottom, borderPaint)
            for (dx in dateXList) {
                canvas.drawLine(dx, rowTop, dx, rowBottom, borderPaint)
            }
            canvas.drawLine(xLast, rowTop, xLast, rowBottom, borderPaint)

            val globalSrNo = startIdx + rowIndex + 1
            boldPaint.textAlign = Paint.Align.CENTER
            boldPaint.textSize = 12f
            canvas.drawText(globalSrNo.toString(), (x0 + x1) / 2f, rowTop + 33f, boldPaint)

            boldPaint.textAlign = Paint.Align.CENTER
            boldPaint.textSize = 11.5f
            val nameY = rowTop + 24f
            val desigY = rowTop + 40f
            canvas.drawText(entry.employee.name, (x1 + x2) / 2f, nameY, boldPaint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 9.5f
            canvas.drawText(entry.employee.designation, (x1 + x2) / 2f, desigY, textPaint)

            val subLabels = listOf("TIME IN", "SIGN", "TIME OUT", "SIGN")
            for (subIdx in 0 until 4) {
                val subY = rowTop + subIdx * subRowHeight
                if (subIdx > 0) {
                    drawHorizontalLineSkippingSpecialCols(subY, x2, xLast)
                }
                boldPaint.textAlign = Paint.Align.CENTER
                boldPaint.textSize = 8f
                canvas.drawText(subLabels[subIdx], (x2 + x3) / 2f, subY + 10.5f, boldPaint)
            }
            boldPaint.textSize = 11.5f

            boldPaint.textAlign = Paint.Align.CENTER
            boldPaint.textSize = 13.5f
            val daysStr = String.format(Locale.US, "%02d", entry.daysAttended)
            canvas.drawText(daysStr, (xLast + xEnd) / 2f, rowTop + 34f, boldPaint)
            boldPaint.textSize = 11.5f

            currentY += rowBlockHeight
        }

        if (specialCols.isNotEmpty() && pageEntries.isNotEmpty()) {
            val availableHeight = currentY - tableRowsTop
            val colCenterY = (tableRowsTop + currentY) / 2f

            for ((colIdx, labelText) in specialCols) {
                val colXStart = dateXList[colIdx]
                val colXEnd = if (colIdx + 1 < dateCols.size) dateXList[colIdx + 1] else xLast
                val colCenterX = (colXStart + colXEnd) / 2f
                val colWidth = colXEnd - colXStart

                val bigOffDayPaint = Paint().apply {
                    color = Color.BLACK
                    typeface = bookmanBld
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                }

                val maxAllowedLength = availableHeight * 0.82f
                val maxAllowedThickness = colWidth * 0.65f

                var targetSize = 20f
                bigOffDayPaint.textSize = targetSize
                val measuredLength = bigOffDayPaint.measureText(labelText)
                if (measuredLength > maxAllowedLength) {
                    targetSize *= (maxAllowedLength / measuredLength)
                }
                if (targetSize > maxAllowedThickness) {
                    targetSize = maxAllowedThickness
                }
                bigOffDayPaint.textSize = targetSize.coerceIn(6.5f, 20f)

                val fontMetrics = bigOffDayPaint.fontMetrics
                val verticalOffset = (fontMetrics.descent + fontMetrics.ascent) / 2f

                canvas.save()
                canvas.rotate(-90f, colCenterX, colCenterY)
                canvas.drawText(labelText, colCenterX, colCenterY - verticalOffset, bigOffDayPaint)
                canvas.restore()
            }
        }

        canvas.drawLine(leftMargin, tableTop, leftMargin, currentY, thickBorderPaint)
        canvas.drawLine(rightMargin, tableTop, rightMargin, currentY, thickBorderPaint)
        canvas.drawLine(leftMargin, currentY, rightMargin, currentY, thickBorderPaint)
    }

    /**
     * Generates Daily Attendance PDF in A4 Landscape mode
     */
    fun generateAttendancePdf(
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>
    ): File {
        val doc = PdfDocument()
        val pageWidth = 842 // A4 Landscape width
        val pageHeight = 595 // A4 Landscape height

        val rowsPerPage = 7
        val pagesCount = (entries.size + rowsPerPage - 1) / rowsPerPage.coerceAtLeast(1)
        val totalPages = if (pagesCount == 0) 1 else pagesCount

        for (pageIndex in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            renderAttendancePage(page.canvas, context, session, entries, pageIndex, totalPages, rowsPerPage)
            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
        val sanitized = session.monthYear.replace(" ", "_").replace("/", "-")
        val outputFile = File(dir, "Daily_Attendance_${sanitized}.pdf")
        FileOutputStream(outputFile).use { out ->
            doc.writeTo(out)
        }
        doc.close()

        try {
            val vvdcDir = CsvAndBackupHelper.getVvdcBackupDirectory(context)
            outputFile.copyTo(File(vvdcDir, outputFile.name), overwrite = true)
        } catch (_: Exception) {}

        return outputFile
    }

    /**
     * Renders Non-Teaching Staff Bill (Payment Bill) matching p2.pdf onto the provided canvas.
     */
    fun renderRemunerationBill(
        canvas: Canvas,
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>
    ) {
        renderRemunerationBillPage(
            canvas = canvas,
            context = context,
            session = session,
            pageEntries = entries,
            startSrNo = 1,
            pageIndex = 0,
            totalPages = 1,
            allEntries = entries
        )
    }

    fun renderRemunerationBillPage(
        canvas: Canvas,
        context: Context,
        session: AttendanceSession,
        pageEntries: List<StaffAttendanceEntry>,
        startSrNo: Int,
        pageIndex: Int,
        totalPages: Int,
        allEntries: List<StaffAttendanceEntry>
    ) {
        val bookmanReg = getBookmanRegular(context)
        val bookmanBld = getBookmanBold(context)

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val thickBorderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }

        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = bookmanReg
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val leftMargin = 24f
        val rightMargin = 818f
        var currentY = 36f

        val dateRange = IndianTimeHelper.formatSessionDateRangeSlash(session)
        val commonRate = session.dailyPayRate?.toInt()
            ?: allEntries.firstOrNull()?.employee?.perDayRate?.toInt()
            ?: 600

        // 9 Columns matching p2.pdf exactly:
        // Sr(29) | Name(169) | Section(129) | Gender(49) | Bank Acc(107) | IFSC(104) | Days(56) | Rate(62) | Total(89)
        val colWidths = floatArrayOf(29f, 169f, 129f, 49f, 107f, 104f, 56f, 62f, 89f)
        val xPositions = FloatArray(colWidths.size + 1)
        xPositions[0] = leftMargin
        for (i in colWidths.indices) {
            xPositions[i + 1] = xPositions[i] + colWidths[i]
        }

        val headerTop = currentY
        val headerSplitY = headerTop + 65f
        val headerBottom = headerTop + 98f

        canvas.drawRect(leftMargin, headerTop, rightMargin, headerBottom, thickBorderPaint)

        canvas.drawLine(xPositions[1], headerTop, xPositions[1], headerBottom, borderPaint)
        canvas.drawLine(xPositions[2], headerTop, xPositions[2], headerBottom, borderPaint)
        canvas.drawLine(xPositions[3], headerTop, xPositions[3], headerBottom, borderPaint)
        canvas.drawLine(xPositions[4], headerTop, xPositions[4], headerBottom, borderPaint)
        canvas.drawLine(xPositions[5], headerTop, xPositions[5], headerBottom, borderPaint)
        canvas.drawLine(xPositions[6], headerTop, xPositions[6], headerBottom, borderPaint)
        canvas.drawLine(xPositions[8], headerTop, xPositions[8], headerBottom, borderPaint)

        canvas.drawLine(xPositions[6], headerSplitY, xPositions[8], headerSplitY, borderPaint)
        canvas.drawLine(xPositions[7], headerSplitY, xPositions[7], headerBottom, borderPaint)

        boldPaint.textAlign = Paint.Align.CENTER
        boldPaint.textSize = 10f
        canvas.drawText("Sr.", (xPositions[0] + xPositions[1]) / 2f, headerTop + 45f, boldPaint)
        canvas.drawText("No.", (xPositions[0] + xPositions[1]) / 2f, headerTop + 57f, boldPaint)

        canvas.drawText("Name", (xPositions[1] + xPositions[2]) / 2f, headerTop + 52f, boldPaint)
        canvas.drawText("Section", (xPositions[2] + xPositions[3]) / 2f, headerTop + 52f, boldPaint)
        canvas.drawText("Gender", (xPositions[3] + xPositions[4]) / 2f, headerTop + 52f, boldPaint)
        canvas.drawText("Account Number", (xPositions[4] + xPositions[5]) / 2f, headerTop + 52f, boldPaint)
        canvas.drawText("IFSC Code", (xPositions[5] + xPositions[6]) / 2f, headerTop + 52f, boldPaint)

        val groupCenterX = (xPositions[6] + xPositions[8]) / 2f
        boldPaint.textSize = 9.5f
        canvas.drawText("Total Present Days", groupCenterX, headerTop + 18f, boldPaint)
        canvas.drawText("From", groupCenterX, headerTop + 31f, boldPaint)
        canvas.drawText("${dateRange.first} to", groupCenterX, headerTop + 44f, boldPaint)
        canvas.drawText(dateRange.second, groupCenterX, headerTop + 57f, boldPaint)

        boldPaint.textSize = 9.5f
        canvas.drawText("Days", (xPositions[6] + xPositions[7]) / 2f, headerSplitY + 20f, boldPaint)
        canvas.drawText("Rs. $commonRate", (xPositions[7] + xPositions[8]) / 2f, headerSplitY + 14f, boldPaint)
        canvas.drawText("Per Day", (xPositions[7] + xPositions[8]) / 2f, headerSplitY + 26f, boldPaint)

        boldPaint.textSize = 10f
        canvas.drawText("Total Amount", (xPositions[8] + xPositions[9]) / 2f, headerTop + 52f, boldPaint)

        currentY = headerBottom

        val rowHeight = 44f
        val tableRowsTop = currentY

        for ((idx, entry) in pageEntries.withIndex()) {
            val rowTop = currentY
            val rowBottom = rowTop + rowHeight

            for (x in xPositions) {
                canvas.drawLine(x, rowTop, x, rowBottom, borderPaint)
            }
            canvas.drawLine(leftMargin, rowBottom, xPositions[2], rowBottom, borderPaint)
            canvas.drawLine(xPositions[3], rowBottom, rightMargin, rowBottom, borderPaint)

            val effRate = session.effectiveRateFor(entry.employee)
            val amount = entry.daysAttended * effRate

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 11f
            canvas.drawText((startSrNo + idx).toString(), (xPositions[0] + xPositions[1]) / 2f, rowTop + 26f, textPaint)

            canvas.drawText(entry.employee.cleanName, (xPositions[1] + xPositions[2]) / 2f, rowTop + 26f, textPaint)

            canvas.drawText(entry.employee.resolvedGender, (xPositions[3] + xPositions[4]) / 2f, rowTop + 26f, textPaint)
            canvas.drawText(entry.employee.bankAccountNo, (xPositions[4] + xPositions[5]) / 2f, rowTop + 26f, textPaint)
            canvas.drawText(entry.employee.ifscCode, (xPositions[5] + xPositions[6]) / 2f, rowTop + 26f, textPaint)
            canvas.drawText(entry.daysAttended.toString(), (xPositions[6] + xPositions[7]) / 2f, rowTop + 26f, textPaint)
            canvas.drawText(effRate.toInt().toString(), (xPositions[7] + xPositions[8]) / 2f, rowTop + 26f, textPaint)
            canvas.drawText(amount.toInt().toString(), (xPositions[8] + xPositions[9]) / 2f, rowTop + 26f, textPaint)

            currentY += rowHeight
        }

        val tableRowsBottom = currentY
        canvas.drawLine(leftMargin, tableRowsBottom, rightMargin, tableRowsBottom, borderPaint)

        if (pageEntries.isNotEmpty()) {
            val secCenterX = (xPositions[2] + xPositions[3]) / 2f
            val secCenterY = (tableRowsTop + tableRowsBottom) / 2f
            boldPaint.textAlign = Paint.Align.CENTER
            boldPaint.textSize = 10f

            val collegeName = com.uom.vvdmc.ntsc.util.CollegeProfileManager.getProfile(context).collegeName.trim()
            val secLines = buildList {
                val words = collegeName.split(Regex("\\s+")).filter { it.isNotBlank() }
                var current = ""
                for (w in words) {
                    val candidate = if (current.isEmpty()) w else "$current $w"
                    if (candidate.length <= 16) {
                        current = candidate
                    } else {
                        if (current.isNotEmpty()) add(current)
                        current = w
                    }
                }
                if (current.isNotEmpty()) add(current)
            }.ifEmpty { listOf("College") }
            val secLineH = 14f
            var startTextY = secCenterY - ((secLines.size * secLineH) / 2f) + (secLineH * 0.75f)
            for (l in secLines) {
                canvas.drawText(l, secCenterX, startTextY, boldPaint)
                startTextY += secLineH
            }
        }

        if (pageIndex == totalPages - 1) {
            val grandTotalDays = allEntries.sumOf { it.daysAttended }
            val grandTotalAmount = allEntries.sumOf { it.daysAttended * session.effectiveRateFor(it.employee) }

            val totalRowHeight = 32f
            canvas.drawRect(leftMargin, currentY, rightMargin, currentY + totalRowHeight, thickBorderPaint)

            canvas.drawLine(xPositions[6], currentY, xPositions[6], currentY + totalRowHeight, borderPaint)
            canvas.drawLine(xPositions[7], currentY, xPositions[7], currentY + totalRowHeight, borderPaint)
            canvas.drawLine(xPositions[8], currentY, xPositions[8], currentY + totalRowHeight, borderPaint)

            boldPaint.textAlign = Paint.Align.CENTER
            boldPaint.textSize = 11.5f
            canvas.drawText("TOTAL", (xPositions[0] + xPositions[6]) / 2f, currentY + 21f, boldPaint)
            canvas.drawText(grandTotalDays.toString(), (xPositions[6] + xPositions[7]) / 2f, currentY + 21f, boldPaint)
            canvas.drawText(String.format(Locale.US, "₹ %,.0f", grandTotalAmount), (xPositions[8] + xPositions[9]) / 2f, currentY + 21f, boldPaint)
            currentY += totalRowHeight + 16f

            boldPaint.textSize = 11f
            val amountInWords = IndianNumberToWordsHelper.convertToWords(grandTotalAmount)
            canvas.drawText("Total Amount in Words: $amountInWords", (leftMargin + rightMargin) / 2f, currentY + 10f, boldPaint)
        } else {
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.textSize = 9.5f
            canvas.drawText("Continued on next page (Page ${pageIndex + 1} of $totalPages)", rightMargin, currentY + 18f, textPaint)
        }
    }

    /**
     * Generates Non-Teaching Staff Bill PDF in A4 Landscape mode
     */
    fun generateRemunerationBillPdf(
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>
    ): File {
        val doc = PdfDocument()
        val pageWidth = 842 // A4 Landscape width
        val pageHeight = 595 // A4 Landscape height
        val rowsPerPage = 8
        val totalPages = ((entries.size + rowsPerPage - 1) / rowsPerPage).coerceAtLeast(1)

        for (pageIdx in 0 until totalPages) {
            val startIdx = pageIdx * rowsPerPage
            val endIdx = minOf(startIdx + rowsPerPage, entries.size)
            val pageEntries = if (startIdx < entries.size) entries.subList(startIdx, endIdx) else emptyList()

            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            renderRemunerationBillPage(
                canvas = page.canvas,
                context = context,
                session = session,
                pageEntries = pageEntries,
                startSrNo = startIdx + 1,
                pageIndex = pageIdx,
                totalPages = totalPages,
                allEntries = entries
            )
            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
        val sanitized = session.monthYear.replace(" ", "_").replace("/", "-")
        val outputFile = File(dir, "Non_Teaching_Staff_Bill_${sanitized}.pdf")
        FileOutputStream(outputFile).use { out ->
            doc.writeTo(out)
        }
        doc.close()

        try {
            val vvdcDir = CsvAndBackupHelper.getVvdcBackupDirectory(context)
            outputFile.copyTo(File(vvdcDir, outputFile.name), overwrite = true)
        } catch (_: Exception) {}

        return outputFile
    }

    /**
     * Renders Official Covering Letter matching p1.pdf onto the provided canvas.
     */
    fun renderCoverLetter(
        canvas: Canvas,
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>,
        config: LetterHeadConfig
    ) {
        val bookmanReg = getBookmanRegular(context)
        val bookmanBld = getBookmanBold(context)

        // 1. Logo (Crest)
        try {
            val logoBmp = BitmapFactory.decodeResource(context.resources, R.drawable.college_logo)
            if (logoBmp != null) {
                val dstRect = android.graphics.RectF(30f, 26f, 134f, 126f)
                canvas.drawBitmap(logoBmp, null, dstRect, null)
            }
        } catch (_: Exception) {}

        // 2. Letterhead English Header
        val headerPaint = Paint().apply {
            color = Color.BLACK
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val centerX = 345f

        headerPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        headerPaint.textSize = 12f
        canvas.drawText("University of Mumbai’s", centerX, 44f, headerPaint)

        headerPaint.typeface = bookmanBld
        headerPaint.textSize = 12.5f
        canvas.drawText("VIJAYALAKSHMI VISHWANATH DALVIE COLLEGE", centerX, 60f, headerPaint)

        headerPaint.typeface = bookmanReg
        headerPaint.textSize = 8.5f
        canvas.drawText("(RUSA and Govt. of Maharashtra Funded Model Degree College)", centerX, 74f, headerPaint)
        canvas.drawText("NH-66, At Post-Talere, Tal- Kankavali, Dist. - Sindhudurg - 416801. (M.S.)", centerX, 88f, headerPaint)
        canvas.drawText("(Reg. No.-Aff./ICD/1983/2014)", centerX, 102f, headerPaint)

        headerPaint.textSize = 8.5f
        headerPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("Email- dalviecollege@mu.ac.in", 155f, 118f, headerPaint)
        headerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Contact No. 02367-240241", 555f, 118f, headerPaint)

        // Dividing Line
        val linePaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 1.2f
        }
        canvas.drawLine(20f, 138f, 575f, 138f, linePaint)

        // 3. Reference No and Date
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = bookmanReg
            isAntiAlias = true
        }

        canvas.drawText(config.referenceNo, 40f, 154f, textPaint)
        val dateText = if (config.outwardDate.isNotBlank()) "Date – ${config.outwardDate}" else "Date –"
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(dateText, 440f, 154f, textPaint)

        // Helper for Devanagari text
        val devanagariPaint = android.text.TextPaint().apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        fun drawStaticText(text: String, x: Float, y: Float, width: Int): Float {
            val layout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.text.StaticLayout.Builder.obtain(text, 0, text.length, devanagariPaint, width)
                    .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.15f)
                    .setIncludePad(true)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                android.text.StaticLayout(text, devanagariPaint, width, android.text.Layout.Alignment.ALIGN_NORMAL, 1.15f, 2f, true)
            }
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
        }

        // 4. Addressee (प्रति)
        var curY = 170f
        curY += drawStaticText(config.addressee, 40f, curY, 515) + 12f

        // 5. Subject (विषय)
        val marathiDateRange = IndianTimeHelper.formatSessionDateRangeMarathiWords(session)
        val subjectText = config.subjectTemplate.replace("{DATES_MARATHI}", marathiDateRange)

        val subjectPaint = android.text.TextPaint().apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val subjLayout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.text.StaticLayout.Builder.obtain(subjectText, 0, subjectText.length, subjectPaint, 475)
                .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.15f)
                .build()
        } else {
            @Suppress("DEPRECATION")
            android.text.StaticLayout(subjectText, subjectPaint, 475, android.text.Layout.Alignment.ALIGN_NORMAL, 1.15f, 2f, true)
        }
        canvas.save()
        canvas.translate(80f, curY)
        subjLayout.draw(canvas)
        canvas.restore()

        // Dynamically underline the {DATES_MARATHI} span wherever it falls in subjectTemplate
        val dateStartIdx = subjectText.indexOf(marathiDateRange)
        if (dateStartIdx >= 0) {
            val dateEndIdx = (dateStartIdx + marathiDateRange.length).coerceAtMost(subjectText.length)
            val startLine = subjLayout.getLineForOffset(dateStartIdx)
            val endLine = subjLayout.getLineForOffset(dateEndIdx)
            val underlinePaint = Paint().apply {
                color = Color.BLACK
                strokeWidth = 1f
            }
            for (lineIdx in startLine..endLine) {
                val lineStartChar = if (lineIdx == startLine) dateStartIdx else subjLayout.getLineStart(lineIdx)
                val lineEndChar = if (lineIdx == endLine) dateEndIdx else subjLayout.getLineEnd(lineIdx)
                val xStart = 80f + subjLayout.getPrimaryHorizontal(lineStartChar)
                val xEnd = 80f + subjLayout.getPrimaryHorizontal(lineEndChar)
                val lineBottomY = curY + subjLayout.getLineBaseline(lineIdx) + 2.5f
                if (xEnd > xStart) {
                    canvas.drawLine(xStart, lineBottomY, xEnd, lineBottomY, underlinePaint)
                }
            }
        }

        curY += subjLayout.height.toFloat() + 14f

        // 6. Mahoday (महोदय)
        canvas.drawText("महोदय,", 40f, curY, devanagariPaint)
        curY += 16f

        // 7. Paragraph 1
        curY += drawStaticText(config.paragraph1, 40f, curY, 515) + 12f

        // 8. Paragraph 2 (with dynamic dates & amounts)
        val (startSlash, endSlash) = IndianTimeHelper.formatSessionDateRangeSlashMarathi(session)
        val totalAmount = entries.sumOf { it.daysAttended * session.effectiveRateFor(it.employee).toInt() }
        val totalDigits = IndianTimeHelper.toMarathiDigits(String.format(Locale.US, "%,d", totalAmount))
        val amountWordsMarathi = IndianTimeHelper.convertAmountToMarathiWords(totalAmount.toLong())

        val para2Text = config.paragraph2Template
            .replace("{START_DATE}", startSlash)
            .replace("{END_DATE}", endSlash)
            .replace("{TOTAL_AMOUNT}", totalDigits)
            .replace("{AMOUNT_IN_WORDS}", amountWordsMarathi)

        curY += drawStaticText(para2Text, 40f, curY, 515) + 14f

        // 9. Staff Table - Uniform row heights and crisp grid lines
        val colX = floatArrayOf(40f, 195f, 335f, 415f, 475f, 555f)
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val tableTop = curY
        val headerHeight = 32f

        // Draw Table Header Box
        canvas.drawRect(colX[0], tableTop, colX[5], tableTop + headerHeight, borderPaint)
        for (i in 1..4) {
            canvas.drawLine(colX[i], tableTop, colX[i], tableTop + headerHeight, borderPaint)
        }

        val headerTextPaint = android.text.TextPaint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        fun drawCellCentered(text: String, left: Float, right: Float, top: Float, height: Float, paint: Paint) {
            val lines = text.split("\n")
            val totalH = lines.size * 12f
            var textY = top + (height - totalH) / 2f + 10f
            for (line in lines) {
                canvas.drawText(line, (left + right) / 2f, textY, paint)
                textY += 12f
            }
        }

        drawCellCentered("कर्मचाऱ्यांचे नाव", colX[0], colX[1], tableTop, headerHeight, headerTextPaint)
        drawCellCentered("पद", colX[1], colX[2], tableTop, headerHeight, headerTextPaint)
        drawCellCentered("उपस्थित\nदिवस", colX[2], colX[3], tableTop, headerHeight, headerTextPaint)
        drawCellCentered("प्रति\nदिन", colX[3], colX[4], tableTop, headerHeight, headerTextPaint)
        drawCellCentered("एकूण\nरक्कम", colX[4], colX[5], tableTop, headerHeight, headerTextPaint)

        var rowY = tableTop + headerHeight
        val dataTextPaint = android.text.TextPaint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        val centerTextPaint = android.text.TextPaint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val rowHeight = if (entries.size <= 8) 26f else 21f
        val firstPageMaxRows = 11
        val firstPageEntries = if (entries.size > firstPageMaxRows) entries.take(firstPageMaxRows) else entries

        for (entry in firstPageEntries) {
            val emp = entry.employee
            val name = emp.marathiName
            val desig = emp.marathiDesignation
            val daysStr = IndianTimeHelper.toMarathiDigits(entry.daysAttended.toString())
            val effRate = session.effectiveRateFor(emp).toInt()
            val rateStr = "${IndianTimeHelper.toMarathiDigits(effRate.toString())}/-"
            val lineAmount = entry.daysAttended * effRate
            val amountStr = IndianTimeHelper.toMarathiDigits(lineAmount.toString())

            canvas.drawRect(colX[0], rowY, colX[5], rowY + rowHeight, borderPaint)
            for (i in 1..4) {
                canvas.drawLine(colX[i], rowY, colX[i], rowY + rowHeight, borderPaint)
            }

            val nameLines = name.split("\n")
            var nY = rowY + (rowHeight - nameLines.size * 11f) / 2f + 9f
            for (l in nameLines) {
                canvas.drawText(l, colX[0] + 6f, nY, dataTextPaint)
                nY += 11f
            }

            drawCellCentered(desig, colX[1], colX[2], rowY, rowHeight, centerTextPaint)
            drawCellCentered(daysStr, colX[2], colX[3], rowY, rowHeight, centerTextPaint)
            drawCellCentered(rateStr, colX[3], colX[4], rowY, rowHeight, centerTextPaint)
            drawCellCentered(amountStr, colX[4], colX[5], rowY, rowHeight, centerTextPaint)

            rowY += rowHeight
        }

        if (entries.size <= firstPageMaxRows) {
            // 10. Signatory (Bottom Right - Right-aligned on page, centered with respect to each other)
            val sigCenterX = 485f
            var sigY = (rowY + 55f).coerceAtLeast(735f).coerceAtMost(790f)
            val sigBold = android.text.TextPaint().apply {
                color = Color.BLACK
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }
            val sigReg = android.text.TextPaint().apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.DEFAULT
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }

            canvas.drawText(config.signatoryName, sigCenterX, sigY, sigBold)
            sigY += 14f
            for (line in config.signatoryDesignation.split("\n")) {
                canvas.drawText(line, sigCenterX, sigY, sigReg)
                sigY += 14f
            }
        } else {
            val contPaint = android.text.TextPaint().apply {
                color = Color.DKGRAY
                textSize = 9f
                typeface = Typeface.DEFAULT
                isAntiAlias = true
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("पुढील पानावर सुरू...", colX[5], rowY + 18f, contPaint)
        }
    }

    private fun renderCoverLetterContinuationPage(
        canvas: Canvas,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>,
        config: LetterHeadConfig,
        includeSignatory: Boolean
    ) {
        val colX = floatArrayOf(40f, 195f, 335f, 415f, 475f, 555f)
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val headerTextPaint = android.text.TextPaint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val dataTextPaint = android.text.TextPaint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }
        val centerTextPaint = android.text.TextPaint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        fun drawCellCentered(text: String, left: Float, right: Float, top: Float, height: Float, paint: Paint) {
            val lines = text.split("\n")
            val totalH = lines.size * 12f
            var textY = top + (height - totalH) / 2f + 10f
            for (line in lines) {
                canvas.drawText(line, (left + right) / 2f, textY, paint)
                textY += 12f
            }
        }

        val tableTop = 48f
        val headerHeight = 32f
        canvas.drawRect(colX[0], tableTop, colX[5], tableTop + headerHeight, borderPaint)
        for (i in 1..4) {
            canvas.drawLine(colX[i], tableTop, colX[i], tableTop + headerHeight, borderPaint)
        }
        drawCellCentered("कर्मचाऱ्यांचे नाव", colX[0], colX[1], tableTop, headerHeight, headerTextPaint)
        drawCellCentered("पद", colX[1], colX[2], tableTop, headerHeight, headerTextPaint)
        drawCellCentered("उपस्थित\nदिवस", colX[2], colX[3], tableTop, headerHeight, headerTextPaint)
        drawCellCentered("प्रति\nदिन", colX[3], colX[4], tableTop, headerHeight, headerTextPaint)
        drawCellCentered("एकूण\nरक्कम", colX[4], colX[5], tableTop, headerHeight, headerTextPaint)

        var rowY = tableTop + headerHeight
        val rowHeight = 26f
        for (entry in entries) {
            val emp = entry.employee
            canvas.drawRect(colX[0], rowY, colX[5], rowY + rowHeight, borderPaint)
            for (i in 1..4) {
                canvas.drawLine(colX[i], rowY, colX[i], rowY + rowHeight, borderPaint)
            }
            val nameLines = emp.marathiName.split("\n")
            var nY = rowY + (rowHeight - nameLines.size * 11f) / 2f + 9f
            for (l in nameLines) {
                canvas.drawText(l, colX[0] + 6f, nY, dataTextPaint)
                nY += 11f
            }
            drawCellCentered(emp.marathiDesignation, colX[1], colX[2], rowY, rowHeight, centerTextPaint)
            drawCellCentered(IndianTimeHelper.toMarathiDigits(entry.daysAttended.toString()), colX[2], colX[3], rowY, rowHeight, centerTextPaint)
            val effRate = session.effectiveRateFor(emp).toInt()
            drawCellCentered("${IndianTimeHelper.toMarathiDigits(effRate.toString())}/-", colX[3], colX[4], rowY, rowHeight, centerTextPaint)
            drawCellCentered(IndianTimeHelper.toMarathiDigits((entry.daysAttended * effRate).toString()), colX[4], colX[5], rowY, rowHeight, centerTextPaint)
            rowY += rowHeight
        }

        if (includeSignatory) {
            val sigCenterX = 485f
            var sigY = (rowY + 55f).coerceAtMost(785f)
            val sigBold = android.text.TextPaint().apply {
                color = Color.BLACK
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }
            val sigReg = android.text.TextPaint().apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.DEFAULT
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(config.signatoryName, sigCenterX, sigY, sigBold)
            sigY += 14f
            for (line in config.signatoryDesignation.split("\n")) {
                canvas.drawText(line, sigCenterX, sigY, sigReg)
                sigY += 14f
            }
        }
    }

    /**
     * Generates Official Covering Letter (साप्ताहिक मानधन सादर पत्र) in A4 Portrait mode matching p1.pdf
     */
    fun generateCoverLetterPdf(
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>,
        config: LetterHeadConfig = LetterHeadPreferences.getConfig(context)
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 Portrait width
        val pageHeight = 842 // A4 Portrait height

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        renderCoverLetter(page.canvas, context, session, entries, config)
        doc.finishPage(page)

        if (entries.size > 11) {
            val remaining = entries.drop(11)
            val chunks = remaining.chunked(22)
            chunks.forEachIndexed { idx, chunk ->
                val pInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 2).create()
                val p = doc.startPage(pInfo)
                renderCoverLetterContinuationPage(
                    canvas = p.canvas,
                    session = session,
                    entries = chunk,
                    config = config,
                    includeSignatory = idx == chunks.lastIndex
                )
                doc.finishPage(p)
            }
        }

        val dir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
        val sanitized = session.monthYear.replace(" ", "_").replace("/", "-")
        val outputFile = File(dir, "Covering_Letter_${sanitized}.pdf")
        FileOutputStream(outputFile).use { out ->
            doc.writeTo(out)
        }
        doc.close()

        try {
            val vvdcDir = CsvAndBackupHelper.getVvdcBackupDirectory(context)
            outputFile.copyTo(File(vvdcDir, outputFile.name), overwrite = true)
        } catch (_: Exception) {}

        return outputFile
    }

    /**
     * Generates a combined Finalized Weekly Report in the user's requested order:
     * Page 1(+): Covering Letter (A4 Portrait)
     * Page 2(+): Staff Bill (A4 Landscape)
     * Page 3(+): Attendance Sheet (A4 Landscape)
     */
    fun generateFinalizedBundlePdf(
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>,
        config: LetterHeadConfig = LetterHeadPreferences.getConfig(context)
    ): File {
        val doc = PdfDocument()
        var pageNum = 1

        // 1. Covering Letter (A4 Portrait 595x842)
        val p1Info = PdfDocument.PageInfo.Builder(595, 842, pageNum++).create()
        val page1 = doc.startPage(p1Info)
        renderCoverLetter(page1.canvas, context, session, entries, config)
        doc.finishPage(page1)

        if (entries.size > 11) {
            val remaining = entries.drop(11)
            val chunks = remaining.chunked(22)
            chunks.forEachIndexed { idx, chunk ->
                val pContInfo = PdfDocument.PageInfo.Builder(595, 842, pageNum++).create()
                val pCont = doc.startPage(pContInfo)
                renderCoverLetterContinuationPage(
                    canvas = pCont.canvas,
                    session = session,
                    entries = chunk,
                    config = config,
                    includeSignatory = idx == chunks.lastIndex
                )
                doc.finishPage(pCont)
            }
        }

        // 2. Staff Bill / Remuneration Bill (A4 Landscape 842x595)
        val billRowsPerPage = 8
        val billTotalPages = ((entries.size + billRowsPerPage - 1) / billRowsPerPage).coerceAtLeast(1)
        for (billIdx in 0 until billTotalPages) {
            val startIdx = billIdx * billRowsPerPage
            val endIdx = minOf(startIdx + billRowsPerPage, entries.size)
            val pageEntries = if (startIdx < entries.size) entries.subList(startIdx, endIdx) else emptyList()
            val p2Info = PdfDocument.PageInfo.Builder(842, 595, pageNum++).create()
            val page2 = doc.startPage(p2Info)
            renderRemunerationBillPage(
                canvas = page2.canvas,
                context = context,
                session = session,
                pageEntries = pageEntries,
                startSrNo = startIdx + 1,
                pageIndex = billIdx,
                totalPages = billTotalPages,
                allEntries = entries
            )
            doc.finishPage(page2)
        }

        // 3. Daily Attendance Sheet (A4 Landscape 842x595)
        val rowsPerPage = 7
        val pagesCount = (entries.size + rowsPerPage - 1) / rowsPerPage.coerceAtLeast(1)
        val totalAttendancePages = if (pagesCount == 0) 1 else pagesCount
        for (pageIndex in 0 until totalAttendancePages) {
            val p3Info = PdfDocument.PageInfo.Builder(842, 595, pageNum++).create()
            val page3 = doc.startPage(p3Info)
            renderAttendancePage(page3.canvas, context, session, entries, pageIndex, totalAttendancePages, rowsPerPage)
            doc.finishPage(page3)
        }

        val dir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
        val sanitized = session.monthYear.replace(" ", "_").replace("/", "-")
        val outputFile = File(dir, "Finalized_Report_${sanitized}.pdf")
        FileOutputStream(outputFile).use { out ->
            doc.writeTo(out)
        }
        doc.close()

        try {
            val vvdcDir = CsvAndBackupHelper.getVvdcBackupDirectory(context)
            outputFile.copyTo(File(vvdcDir, outputFile.name), overwrite = true)
        } catch (_: Exception) {}

        return outputFile
    }

    /**
     * Generates a Consolidated Monthly or Yearly Attendance & Remuneration Summary PDF (A4 Landscape).
     */
    fun generateMonthlySummaryPdf(
        context: Context,
        monthYear: String,
        monthSessions: List<AttendanceSession>,
        allSessionEntries: Map<Long, List<StaffAttendanceEntry>>,
        employees: List<com.uom.vvdmc.ntsc.data.model.Employee>,
        isYearly: Boolean = false
    ): File {
        val doc = PdfDocument()
        val pageWidth = 842
        val pageHeight = 595
        val bookmanReg = getBookmanRegular(context)
        val bookmanBld = getBookmanBold(context)
        val profile = com.uom.vvdmc.ntsc.util.CollegeProfileManager.getProfile(context)

        data class MonthlyRow(
            val srNo: Int,
            val emp: com.uom.vvdmc.ntsc.data.model.Employee,
            val days: Int,
            val rateLabel: String,
            val paidAmt: Double,
            val pendingAmt: Double,
            val totalAmt: Double
        )

        val relevantEmployees = if (monthSessions.isEmpty()) {
            employees.filter { it.isActive }
        } else {
            employees.filter { emp ->
                monthSessions.any { sess ->
                    (allSessionEntries[sess.id] ?: emptyList()).any { it.employee.id == emp.id }
                }
            }
        }

        val rows = relevantEmployees.mapIndexed { idx, emp ->
            var days = 0
            var paidAmt = 0.0
            var pendingAmt = 0.0
            val ratesUsed = mutableSetOf<Int>()
            for (sess in monthSessions) {
                val entry = (allSessionEntries[sess.id] ?: emptyList()).firstOrNull { it.employee.id == emp.id }
                val d = entry?.daysAttended ?: 0
                days += d
                val effRate = sess.effectiveRateFor(emp)
                if (entry != null) ratesUsed.add(effRate.toInt())
                val amt = d * effRate
                if (sess.isPaid) paidAmt += amt else pendingAmt += amt
            }
            val rateLabel = when {
                ratesUsed.size == 1 -> ratesUsed.first().toString()
                ratesUsed.size > 1 -> ratesUsed.sorted().joinToString("/")
                else -> emp.perDayRate.toInt().toString()
            }
            MonthlyRow(idx + 1, emp, days, rateLabel, paidAmt, pendingAmt, paidAmt + pendingAmt)
        }

        val grandTotalDays = rows.sumOf { it.days }
        val grandTotalPaid = rows.sumOf { it.paidAmt }
        val grandTotalPending = rows.sumOf { it.pendingAmt }
        val grandTotalAmount = rows.sumOf { it.totalAmt }
        val paidWeeksCount = monthSessions.count { it.isPaid }
        val unpaidWeeksCount = monthSessions.size - paidWeeksCount

        val rowsPerPage = 9
        val totalPages = ((rows.size + rowsPerPage - 1) / rowsPerPage).coerceAtLeast(1)

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val thickBorderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 14f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 9.5f
            typeface = bookmanReg
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = bookmanReg
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val leftMargin = 24f
        val rightMargin = 818f
        // 10 cols totaling 794f: Sr(30) | Name(168) | Desig(112) | Acc(106) | IFSC(92) | Days(46) | Rate(50) | Paid(62) | Pending(62) | Total(66)
        val colWidths = floatArrayOf(30f, 168f, 112f, 106f, 92f, 46f, 50f, 62f, 62f, 66f)
        val xPos = FloatArray(colWidths.size + 1)
        xPos[0] = leftMargin
        for (i in colWidths.indices) {
            xPos[i + 1] = xPos[i] + colWidths[i]
        }

        for (pageIdx in 0 until totalPages) {
            val startIdx = pageIdx * rowsPerPage
            val endIdx = minOf(startIdx + rowsPerPage, rows.size)
            val pageRows = if (startIdx < rows.size) rows.subList(startIdx, endIdx) else emptyList()

            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val scopeUpper = if (isYearly) "YEARLY" else "MONTHLY"
            val scopeTitle = if (isYearly) "Yearly" else "Monthly"

            canvas.drawText(profile.collegeName.uppercase(), (leftMargin + rightMargin) / 2f, 36f, titlePaint)
            canvas.drawText(
                "CONSOLIDATED $scopeUpper SUMMARY — $monthYear",
                (leftMargin + rightMargin) / 2f,
                54f,
                boldPaint.apply { textSize = 12f }
            )
            canvas.drawText(
                "Weeks Included: ${monthSessions.size} ($paidWeeksCount Paid, $unpaidWeeksCount Pending) • Page ${pageIdx + 1} of $totalPages",
                (leftMargin + rightMargin) / 2f,
                70f,
                subPaint
            )

            var curY = 84f
            val headerH = 34f
            canvas.drawRect(leftMargin, curY, rightMargin, curY + headerH, thickBorderPaint)
            for (i in 1 until colWidths.size) {
                canvas.drawLine(xPos[i], curY, xPos[i], curY + headerH, borderPaint)
            }

            boldPaint.textSize = 9.5f
            val headers = listOf("Sr.", "Employee Name", "Designation", "Account No.", "IFSC", "Days", "Rate", "Paid (₹)", "Pending", "Total (₹)")
            for (i in headers.indices) {
                canvas.drawText(headers[i], (xPos[i] + xPos[i + 1]) / 2f, curY + 21f, boldPaint)
            }
            curY += headerH

            val rowH = 34f
            for (r in pageRows) {
                canvas.drawRect(leftMargin, curY, rightMargin, curY + rowH, borderPaint)
                for (i in 1 until colWidths.size) {
                    canvas.drawLine(xPos[i], curY, xPos[i], curY + rowH, borderPaint)
                }
                val baseline = curY + 21f
                textPaint.textSize = 9.5f
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(r.srNo.toString(), (xPos[0] + xPos[1]) / 2f, baseline, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(r.emp.cleanName.take(26), xPos[1] + 5f, baseline, textPaint)
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(r.emp.designation.take(18), (xPos[2] + xPos[3]) / 2f, baseline, textPaint)
                canvas.drawText(r.emp.bankAccountNo, (xPos[3] + xPos[4]) / 2f, baseline, textPaint)
                canvas.drawText(r.emp.ifscCode, (xPos[4] + xPos[5]) / 2f, baseline, textPaint)
                canvas.drawText(r.days.toString(), (xPos[5] + xPos[6]) / 2f, baseline, textPaint)
                canvas.drawText(r.rateLabel.take(9), (xPos[6] + xPos[7]) / 2f, baseline, textPaint)
                canvas.drawText(r.paidAmt.toInt().toString(), (xPos[7] + xPos[8]) / 2f, baseline, textPaint)
                canvas.drawText(r.pendingAmt.toInt().toString(), (xPos[8] + xPos[9]) / 2f, baseline, textPaint)
                canvas.drawText(r.totalAmt.toInt().toString(), (xPos[9] + xPos[10]) / 2f, baseline, boldPaint)
                curY += rowH
            }

            if (pageIdx == totalPages - 1) {
                val totalH = 30f
                canvas.drawRect(leftMargin, curY, rightMargin, curY + totalH, thickBorderPaint)
                canvas.drawLine(xPos[5], curY, xPos[5], curY + totalH, borderPaint)
                canvas.drawLine(xPos[6], curY, xPos[6], curY + totalH, borderPaint)
                canvas.drawLine(xPos[7], curY, xPos[7], curY + totalH, borderPaint)
                canvas.drawLine(xPos[8], curY, xPos[8], curY + totalH, borderPaint)
                canvas.drawLine(xPos[9], curY, xPos[9], curY + totalH, borderPaint)

                boldPaint.textSize = 10f
                val totalBase = curY + 19f
                canvas.drawText("$scopeUpper TOTAL", (xPos[0] + xPos[5]) / 2f, totalBase, boldPaint)
                canvas.drawText(grandTotalDays.toString(), (xPos[5] + xPos[6]) / 2f, totalBase, boldPaint)
                canvas.drawText(String.format(Locale.US, "%,.0f", grandTotalPaid), (xPos[7] + xPos[8]) / 2f, totalBase, boldPaint)
                canvas.drawText(String.format(Locale.US, "%,.0f", grandTotalPending), (xPos[8] + xPos[9]) / 2f, totalBase, boldPaint)
                canvas.drawText(String.format(Locale.US, "₹ %,.0f", grandTotalAmount), (xPos[9] + xPos[10]) / 2f, totalBase, boldPaint)
                curY += totalH + 18f

                val words = IndianNumberToWordsHelper.convertToWords(grandTotalAmount)
                canvas.drawText("Total $scopeTitle Amount in Words: $words", (leftMargin + rightMargin) / 2f, curY, boldPaint)

                val sigY = (curY + 52f).coerceAtMost(555f)
                boldPaint.textSize = 9.5f
                canvas.drawText("Prepared By: ${profile.preparedByTitle}", leftMargin + 95f, sigY, boldPaint)
                canvas.drawText("Verified By: ${profile.verifiedByTitle}", (leftMargin + rightMargin) / 2f, sigY, boldPaint)
                canvas.drawText("Approved By: ${profile.approvedByTitle}", rightMargin - 95f, sigY, boldPaint)
            }

            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
        val sanitized = monthYear.replace(" ", "_").replace("/", "-")
        val filePrefix = if (isYearly) "Yearly_Summary" else "Monthly_Summary"
        val outputFile = File(dir, "${filePrefix}_${sanitized}.pdf")
        FileOutputStream(outputFile).use { out ->
            doc.writeTo(out)
        }
        doc.close()

        try {
            val vvdcDir = CsvAndBackupHelper.getVvdcBackupDirectory(context)
            outputFile.copyTo(File(vvdcDir, outputFile.name), overwrite = true)
        } catch (_: Exception) {}

        return outputFile
    }

    /**
     * Generates a clean NEFT / Bank Transfer Sheet PDF (A4 Portrait) listing payable staff with bank details.
     */
    fun generateNeftTransferPdf(
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val bookmanReg = getBookmanRegular(context)
        val bookmanBld = getBookmanBold(context)
        val profile = com.uom.vvdmc.ntsc.util.CollegeProfileManager.getProfile(context)
        val weekLabel = IndianTimeHelper.formatSessionWeekRange(session)
        val payableEntries = entries.filter { it.daysAttended > 0 }
        val grandTotalAmount = payableEntries.sumOf { it.daysAttended * session.effectiveRateFor(it.employee) }
        val rowsPerPage = 16
        val totalPages = ((payableEntries.size + rowsPerPage - 1) / rowsPerPage).coerceAtLeast(1)

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val thickPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 13f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 9.5f
            typeface = bookmanReg
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = bookmanBld
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = bookmanReg
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val leftMargin = 28f
        val rightMargin = 567f
        val colWidths = floatArrayOf(28f, 168f, 128f, 98f, 42f, 75f)
        val xPos = FloatArray(colWidths.size + 1)
        xPos[0] = leftMargin
        for (i in colWidths.indices) xPos[i + 1] = xPos[i] + colWidths[i]

        for (pageIdx in 0 until totalPages) {
            val startIdx = pageIdx * rowsPerPage
            val endIdx = minOf(startIdx + rowsPerPage, payableEntries.size)
            val pageRows = if (startIdx < payableEntries.size) payableEntries.subList(startIdx, endIdx) else emptyList()

            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawText(profile.collegeName.uppercase(), (leftMargin + rightMargin) / 2f, 42f, titlePaint)
            canvas.drawText("BANK NEFT / RTGS TRANSFER STATEMENT", (leftMargin + rightMargin) / 2f, 60f, boldPaint.apply { textSize = 11.5f })
            canvas.drawText(
                "Week: $weekLabel (${session.monthYear}) • Page ${pageIdx + 1} of $totalPages",
                (leftMargin + rightMargin) / 2f,
                76f,
                subPaint
            )

            var curY = 92f
            val headerH = 30f
            canvas.drawRect(leftMargin, curY, rightMargin, curY + headerH, thickPaint)
            for (i in 1 until colWidths.size) {
                canvas.drawLine(xPos[i], curY, xPos[i], curY + headerH, borderPaint)
            }
            boldPaint.textSize = 9f
            val headers = listOf("Sr.", "Beneficiary Name", "Bank Account No.", "IFSC Code", "Days", "Amount (₹)")
            for (i in headers.indices) {
                canvas.drawText(headers[i], (xPos[i] + xPos[i + 1]) / 2f, curY + 19f, boldPaint)
            }
            curY += headerH

            val rowH = 32f
            for ((idx, entry) in pageRows.withIndex()) {
                canvas.drawRect(leftMargin, curY, rightMargin, curY + rowH, borderPaint)
                for (i in 1 until colWidths.size) {
                    canvas.drawLine(xPos[i], curY, xPos[i], curY + rowH, borderPaint)
                }
                val baseY = curY + 20f
                val amt = entry.daysAttended * session.effectiveRateFor(entry.employee)
                textPaint.textSize = 9.2f
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText((startIdx + idx + 1).toString(), (xPos[0] + xPos[1]) / 2f, baseY, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(entry.employee.cleanName.take(28), xPos[1] + 5f, baseY, textPaint)
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(entry.employee.bankAccountNo.ifBlank { "N/A" }, (xPos[2] + xPos[3]) / 2f, baseY, textPaint)
                canvas.drawText(entry.employee.ifscCode.uppercase().ifBlank { "N/A" }, (xPos[3] + xPos[4]) / 2f, baseY, textPaint)
                canvas.drawText(entry.daysAttended.toString(), (xPos[4] + xPos[5]) / 2f, baseY, textPaint)
                boldPaint.textSize = 9.5f
                canvas.drawText(String.format(Locale.US, "%,.0f", amt), (xPos[5] + xPos[6]) / 2f, baseY, boldPaint)
                curY += rowH
            }

            if (pageIdx == totalPages - 1) {
                val totH = 30f
                canvas.drawRect(leftMargin, curY, rightMargin, curY + totH, thickPaint)
                canvas.drawLine(xPos[4], curY, xPos[4], curY + totH, borderPaint)
                canvas.drawLine(xPos[5], curY, xPos[5], curY + totH, borderPaint)
                boldPaint.textSize = 9.5f
                canvas.drawText("TOTAL NEFT PAYABLE", (xPos[0] + xPos[4]) / 2f, curY + 19f, boldPaint)
                canvas.drawText(payableEntries.sumOf { it.daysAttended }.toString(), (xPos[4] + xPos[5]) / 2f, curY + 19f, boldPaint)
                canvas.drawText(String.format(Locale.US, "₹ %,.0f", grandTotalAmount), (xPos[5] + xPos[6]) / 2f, curY + 19f, boldPaint)
                curY += totH + 18f

                val words = IndianNumberToWordsHelper.convertToWords(grandTotalAmount)
                canvas.drawText("Rupees in Words: $words", (leftMargin + rightMargin) / 2f, curY, boldPaint)

                val sigY = (curY + 60f).coerceAtMost(790f)
                canvas.drawText("Prepared By: ${profile.preparedByTitle}", leftMargin + 75f, sigY, boldPaint)
                canvas.drawText("Verified By: ${profile.verifiedByTitle}", (leftMargin + rightMargin) / 2f, sigY, boldPaint)
                canvas.drawText("Approved By: ${profile.approvedByTitle}", rightMargin - 75f, sigY, boldPaint)
            }

            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
        val sanitized = session.monthYear.replace(" ", "_").replace("/", "-")
        val outputFile = File(dir, "NEFT_Transfer_${sanitized}.pdf")
        FileOutputStream(outputFile).use { out -> doc.writeTo(out) }
        doc.close()

        try {
            val vvdcDir = CsvAndBackupHelper.getVvdcBackupDirectory(context)
            outputFile.copyTo(File(vvdcDir, outputFile.name), overwrite = true)
        } catch (_: Exception) {}

        return outputFile
    }

    /**
     * Share PDF file using standard Android Intent
     */
    fun sharePdf(context: Context, pdfFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Document PDF"))
    }

    /**
     * Print PDF using Android PrintManager - Landscape mode
     */
    fun printPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val printAdapter = PdfPrintAdapter(pdfFile)
        printManager.print(
            jobName,
            printAdapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                .build()
        )
    }

    /**
     * Print PDF using Android PrintManager - Portrait mode
     */
    fun printPortraitPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val printAdapter = PdfPrintAdapter(pdfFile)
        printManager.print(
            jobName,
            printAdapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asPortrait())
                .build()
        )
    }

    /**
     * Generates an individual staff attendance & remuneration statement PDF (A4 Portrait).
     */
    fun generateStaffStatementPdf(
        context: Context,
        employee: com.uom.vvdmc.ntsc.data.model.Employee,
        sessions: List<AttendanceSession>,
        allSessionEntries: Map<Long, List<StaffAttendanceEntry>>,
        scopeLabel: String = "All Recorded Weeks"
    ): File {
        val profile = com.uom.vvdmc.ntsc.util.CollegeProfileManager.getProfile(context)
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val leftMargin = 34f
        val rightMargin = 561f

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 13f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val thickPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }

        data class StatementRow(
            val weekLabel: String,
            val monthYear: String,
            val days: Int,
            val amount: Double,
            val statusText: String
        )

        val rows = sessions.mapNotNull { sess ->
            val match = allSessionEntries[sess.id]?.firstOrNull { it.employee.id == employee.id }
                ?: return@mapNotNull null
            val effRate = sess.effectiveRateFor(employee)
            val amt = match.daysAttended * effRate
            val status = if (sess.isPaid) {
                if (sess.paidDate.isNotBlank()) "PAID (${sess.paidDate})" else "PAID"
            } else {
                "PENDING"
            }
            StatementRow(
                weekLabel = IndianTimeHelper.formatSessionWeekRange(sess),
                monthYear = "${sess.monthYear} (₹${effRate.toInt()})",
                days = match.daysAttended,
                amount = amt,
                statusText = status
            )
        }

        val totalDays = rows.sumOf { it.days }
        val totalAmount = rows.sumOf { it.amount }
        val paidAmount = rows.filter { it.statusText.startsWith("PAID") }.sumOf { it.amount }
        val pendingAmount = totalAmount - paidAmount

        val rowsPerPage = 22
        val totalPages = ((rows.size.coerceAtLeast(1) - 1) / rowsPerPage) + 1
        val colWidths = floatArrayOf(30f, 128f, 112f, 52f, 80f, 125f) // sums to 527f = rightMargin - leftMargin
        val xPos = FloatArray(colWidths.size + 1)
        xPos[0] = leftMargin
        for (i in colWidths.indices) xPos[i + 1] = xPos[i] + colWidths[i]

        for (pageIdx in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawText(profile.collegeName.uppercase(), (leftMargin + rightMargin) / 2f, 40f, titlePaint)
            canvas.drawText(
                "INDIVIDUAL STAFF ATTENDANCE & REMUNERATION STATEMENT",
                (leftMargin + rightMargin) / 2f,
                57f,
                boldPaint.apply { textAlign = Paint.Align.CENTER; textSize = 10.5f }
            )
            canvas.drawText(
                "Scope: $scopeLabel  •  Page ${pageIdx + 1} of $totalPages",
                (leftMargin + rightMargin) / 2f,
                72f,
                subPaint
            )

            var curY = 86f
            if (pageIdx == 0) {
                val infoBoxH = 52f
                canvas.drawRect(leftMargin, curY, rightMargin, curY + infoBoxH, borderPaint)
                boldPaint.textAlign = Paint.Align.LEFT
                boldPaint.textSize = 9.5f
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("Name: ${employee.name}", leftMargin + 8f, curY + 16f, boldPaint)
                canvas.drawText("Designation: ${employee.designation}", leftMargin + 8f, curY + 31f, textPaint)
                canvas.drawText(
                    "Bank A/C: ${employee.bankAccountNo.ifBlank { "N/A" }}  |  IFSC: ${employee.ifscCode.ifBlank { "N/A" }}",
                    leftMargin + 8f,
                    curY + 45f,
                    textPaint
                )
                boldPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("Rate: ₹ ${employee.perDayRate.toInt()}/day", rightMargin - 8f, curY + 16f, boldPaint)
                if (employee.marathiName.isNotBlank() && employee.marathiName != employee.name) {
                    textPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(employee.marathiName, rightMargin - 8f, curY + 31f, textPaint)
                }
                curY += infoBoxH + 10f
            }

            val headerH = 26f
            canvas.drawRect(leftMargin, curY, rightMargin, curY + headerH, thickPaint)
            for (i in 1 until colWidths.size) {
                canvas.drawLine(xPos[i], curY, xPos[i], curY + headerH, borderPaint)
            }
            boldPaint.textAlign = Paint.Align.CENTER
            boldPaint.textSize = 8.8f
            val headers = listOf("Sr.", "Week Period", "Month / Year", "Days", "Amount (₹)", "Payment Status")
            for (i in headers.indices) {
                canvas.drawText(headers[i], (xPos[i] + xPos[i + 1]) / 2f, curY + 17f, boldPaint)
            }
            curY += headerH

            val startIdx = pageIdx * rowsPerPage
            val endIdx = minOf(startIdx + rowsPerPage, rows.size)
            val pageRows = if (startIdx < rows.size) rows.subList(startIdx, endIdx) else emptyList()
            val rowH = 24f

            if (pageRows.isEmpty()) {
                canvas.drawRect(leftMargin, curY, rightMargin, curY + rowH, borderPaint)
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("No attendance weeks recorded for this staff member.", (leftMargin + rightMargin) / 2f, curY + 16f, textPaint)
                curY += rowH
            } else {
                for ((idx, row) in pageRows.withIndex()) {
                    canvas.drawRect(leftMargin, curY, rightMargin, curY + rowH, borderPaint)
                    for (i in 1 until colWidths.size) {
                        canvas.drawLine(xPos[i], curY, xPos[i], curY + rowH, borderPaint)
                    }
                    val baseY = curY + 16f
                    textPaint.textSize = 8.6f
                    textPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText((startIdx + idx + 1).toString(), (xPos[0] + xPos[1]) / 2f, baseY, textPaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(row.weekLabel.take(24), xPos[1] + 5f, baseY, textPaint)
                    canvas.drawText(row.monthYear.take(18), xPos[2] + 5f, baseY, textPaint)
                    textPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText(row.days.toString(), (xPos[3] + xPos[4]) / 2f, baseY, textPaint)
                    boldPaint.textSize = 8.8f
                    boldPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText(String.format(Locale.US, "%,.0f", row.amount), (xPos[4] + xPos[5]) / 2f, baseY, boldPaint)
                    textPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText(row.statusText.take(22), (xPos[5] + xPos[6]) / 2f, baseY, textPaint)
                    curY += rowH
                }
            }

            if (pageIdx == totalPages - 1) {
                val totH = 26f
                canvas.drawRect(leftMargin, curY, rightMargin, curY + totH, thickPaint)
                canvas.drawLine(xPos[3], curY, xPos[3], curY + totH, borderPaint)
                canvas.drawLine(xPos[4], curY, xPos[4], curY + totH, borderPaint)
                canvas.drawLine(xPos[5], curY, xPos[5], curY + totH, borderPaint)
                boldPaint.textAlign = Paint.Align.CENTER
                boldPaint.textSize = 9f
                canvas.drawText("TOTAL (${rows.size} WEEKS)", (xPos[0] + xPos[3]) / 2f, curY + 17f, boldPaint)
                canvas.drawText(totalDays.toString(), (xPos[3] + xPos[4]) / 2f, curY + 17f, boldPaint)
                canvas.drawText(String.format(Locale.US, "₹ %,.0f", totalAmount), (xPos[4] + xPos[5]) / 2f, curY + 17f, boldPaint)
                canvas.drawText(
                    "Paid: ₹${String.format(Locale.US, "%,.0f", paidAmount)}",
                    (xPos[5] + xPos[6]) / 2f,
                    curY + 17f,
                    boldPaint
                )
                curY += totH + 14f

                textPaint.textAlign = Paint.Align.LEFT
                textPaint.textSize = 9f
                canvas.drawText(
                    "Paid Total: ₹ ${String.format(Locale.US, "%,.0f", paidAmount)}   |   Pending Total: ₹ ${String.format(Locale.US, "%,.0f", pendingAmount)}",
                    leftMargin,
                    curY,
                    textPaint
                )
                curY += 15f
                boldPaint.textAlign = Paint.Align.LEFT
                boldPaint.textSize = 9f
                canvas.drawText(
                    "Total in Words: ${IndianNumberToWordsHelper.convertToWords(totalAmount)}",
                    leftMargin,
                    curY,
                    boldPaint
                )

                val sigY = (curY + 52f).coerceAtMost(795f)
                boldPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("Prepared By: ${profile.preparedByTitle}", leftMargin + 70f, sigY, boldPaint)
                canvas.drawText("Verified By: ${profile.verifiedByTitle}", (leftMargin + rightMargin) / 2f, sigY, boldPaint)
                canvas.drawText("Approved By: ${profile.approvedByTitle}", rightMargin - 70f, sigY, boldPaint)
            }

            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
        val safeName = employee.cleanName.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "Staff" }
        val outputFile = File(dir, "Statement_${safeName}.pdf")
        FileOutputStream(outputFile).use { out -> doc.writeTo(out) }
        doc.close()

        try {
            val vvdcDir = CsvAndBackupHelper.getVvdcBackupDirectory(context)
            outputFile.copyTo(File(vvdcDir, outputFile.name), overwrite = true)
        } catch (_: Exception) {}

        return outputFile
    }

    /**
     * Open PDF directly in Google Drive PDF Viewer or default System PDF Viewer
     */
    fun openPdfInExternalViewer(context: Context, pdfFile: File) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("com.google.android.apps.docs")
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    pdfFile
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Open PDF Document"))
            } catch (e: Exception) {
                Toast.makeText(context, "No PDF viewer found: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
