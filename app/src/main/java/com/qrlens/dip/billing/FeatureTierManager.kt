package com.qrlens.dip.billing

data class UnlockedFeatureItem(
    val title: String,
    val description: String
)

object FeatureTierManager {
    val unlockedCapabilities: List<UnlockedFeatureItem> = listOf(
        UnlockedFeatureItem("Hybrid Offline Scanning", "CameraX + bundled ML Kit & ZXing decoding across 15+ 1D and 2D formats."),
        UnlockedFeatureItem("Batch History, Undo & Compare", "Filter by format or type, compare any two scans side-by-side, and undo deletions."),
        UnlockedFeatureItem("Inventory & Quantity Tracking", "Attach SKUs, categories, quantities, and product notes to any scan."),
        UnlockedFeatureItem("Full UTF-8 CSV & Batch Export", "Export all, filtered, or selected scan records plus bulk QR code ZIP packages."),
        UnlockedFeatureItem("Custom Styling, SVG & Print", "Customize shapes, gradients, logos, frames, export PNG/SVG, Gallery save, or Print."),
        UnlockedFeatureItem("Custom Product Search Engines", "Configure unlimited barcode lookup URL templates.")
    )
}
