package com.johnnyelectronicgear.foodlog

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec
import com.thelightphone.toolmanager.UploadSpec

@EntryPoint
object ToolEntryPoint : LightEntryPoint {

    /** What the tool shows in the Tool Manager in your computer's browser. */
    override fun getToolManagerManifest(): ClientToolManifest = ClientToolManifest(
        title = "Food Log",
        roots = listOf(
            ClientLeafNode(
                FileBrowserSpec(
                    label = "Export",
                    path = Exports.DIR,
                    headerText = "Your food log, weights and saved foods as CSV (for spreadsheets) and Markdown. " +
                        "Updated every time something changes. Everything is stored on your phone; " +
                        "the only thing that goes online is the words you type into a food search, " +
                        "sent to Open Food Facts.",
                ),
                readOnly = true,
                canBeBackedUp = true,
            ),
            ClientLeafNode(
                UploadSpec(
                    label = "Import",
                    path = Imports.DIR,
                    headerText = "Upload a CSV in the same format as food-log.csv, weight.csv or foods.csv. " +
                        "The tool adds it the next time you open it.",
                    buttonText = "Upload CSV",
                ),
            ),
        ),
    )
}
