package app.moneygoesbrr.text

private fun words(key: String, list: String) = list.split(' ', '\n').filter(String::isNotBlank).map { it to key }

/** Everyday English and Indonesian words, and the built-in category each one means. */
val WORDS: Map<String, String> = (
    words("food", """
        coffee kopi tea teh lunch dinner breakfast brunch snack food drink groceries grocery bread
        milk rice noodles fruit pizza burger makan makanan minum minuman sarapan jajan jajanan nasi
        ayam bakso mie soto sate gorengan roti susu telur sayur buah galon warteg gofood grabfood
        martabak boba""") +
        words("transport", """
        parking parkir gojek grab goride gocar grabcar grabbike maxim taxi taksi ojek ojol bus bis
        train kereta krl mrt lrt angkot bensin petrol gasoline fuel pertalite pertamax toll tol
        transjakarta""") +
        words("bills", """
        listrik electricity pulsa internet wifi rent kos kost kontrakan pdam bpjs insurance asuransi
        tax pajak indihome tagihan bill cicilan installment data kuota""") +
        words("shopping", """
        clothes shirt shoes pants dress bag baju kaos celana sepatu sandal tas jaket jacket tokopedia
        shopee lazada skincare makeup kosmetik laptop charger""") +
        words("health", """
        medicine obat doctor dokter hospital vitamin dentist pharmacy apotek apotik klinik clinic
        masker puskesmas checkup gym paracetamol suplemen""") +
        words("fun", """
        movie movies cinema bioskop film netflix spotify game games steam concert konser karaoke
        holiday liburan museum hobby hobi badminton futsal""") +
        words("salary", "gaji gajian salary")
    ).toMap()

/** With nothing else but [MONEY_WORDS], as in "masuk 500rb" or "add 500k", these mean money that came in. */
val COMING_IN_WORDS: Set<String> =
    "masuk masukin masukkan pemasukan income in add added tambah tambahin tambahkan".split(' ').toSet()
val MONEY_WORDS: Set<String> = setOf("uang", "duit", "money", "cash")

/** With these, a word like "salary" is money going out to someone else. */
val PAYING_WORDS: Set<String> = setOf("paid", "pay", "paying", "bayar", "suster", "mbak", "bibi")

/** Words that change what a line means, so the built-in words can't be trusted with it. */
val AI_WORDS: Set<String> = """
    monday tuesday wednesday thursday friday saturday sunday
    mon tue wed thu fri sat sun
    senin selasa rabu kamis jumat sabtu minggu
    january february march april may june july august september october november december
    jan feb mar apr jun jul aug sep sept oct nov dec
    januari februari maret mei juni juli agustus oktober desember agu okt des
    ago lalu last lusa tomorrow besok next depan tanggal tgl
    semalam from dari transfer return returned
    refund refunded sold sell jual terjual received receive terima diterima dapat dapet
    cashback bonus reimbursed reimburse reimbursement
    pembantu karyawan sopir supir satpam tukang art
""".split(' ', '\n').filter(String::isNotBlank).toSet()
