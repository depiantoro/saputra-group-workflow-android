package com.workflow.ops.core.common

enum class UserRole(val level: Int, val label: String, val shortCode: String) {
    OWNER(1, "Owner", "OWN"),
    ADMIN(2, "Admin", "ADM"),
    SUPERVISOR(3, "Supervisor", "SPV"),
    KARYAWAN(4, "Karyawan", "KRY");

    companion object {
        fun fromName(name: String): UserRole = entries.firstOrNull { it.name == name } ?: KARYAWAN
    }
}

enum class TaskStatus(val label: String) {
    PENDING("Menunggu"),
    IN_PROGRESS("Berjalan"),
    COMPLETED("Selesai"),
    OVERDUE("Terlambat")
}

enum class ReportMethod(val label: String) {
    FORM("Formulir"),
    PHOTO("Foto"),
    OCR("OCR")
}

enum class ReportStatus(val label: String) {
    DRAFT("Draf"),
    SUBMITTED("Menunggu Pemeriksaan"),
    APPROVED("Disetujui"),
    REVISION_REQUIRED("Perlu Revisi")
}

enum class SyncStatus(val label: String) {
    LOCAL_ONLY("Lokal"),
    PENDING("Menunggu Sinkronisasi"),
    SYNCED("Tersinkron"),
    CONFLICT_REVIEW("Konflik — Perlu Tinjauan")
}

enum class WorkDomain(val label: String) {
    MANUFACTURING("Produksi & Manufaktur"),
    ADMINISTRATION("Administrasi"),
    RETAIL_WAREHOUSE("Toko & Gudang"),
    FIELD_WORK("Pekerjaan Lapangan"),
    CONSTRUCTION("Proyek & Konstruksi"),
    SERVICES("Jasa & Layanan")
}
