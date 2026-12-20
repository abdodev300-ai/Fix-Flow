package com.example.domain

enum class PitfallSeverity(val enLabel: String, val arLabel: String) {
  HIGH_RISK("High Risk / Safety", "خطورة عالية / أمان"),
  DIAGNOSTIC_TRAP("Diagnostic Misread", "تشخيص مضلّل"),
  HANDLING_CAUTION("Bench Handling", "حذر أثناء الفك");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

/**
 * Proprietary FixFlow workshop bench reference for common deceptive repair pitfalls.
 * Kept strictly isolated from Open Repair Alliance (CC BY-SA 4.0) datasets and
 * workshop transactional tables in fixflow_workshop.db.
 */
data class RepairPitfallEntry(
  val id: String,
  val category: DeviceCategory,
  val severity: PitfallSeverity,
  val titleEn: String,
  val titleAr: String,
  val apparentSymptomEn: String,
  val apparentSymptomAr: String,
  val hiddenRootCauseEn: String,
  val hiddenRootCauseAr: String,
  val firstBenchCheckEn: String,
  val firstBenchCheckAr: String,
  val safetyWarningEn: String,
  val safetyWarningAr: String,
  val tags: List<String>,
) {
  fun title(isArabic: Boolean): String = if (isArabic) titleAr else titleEn
  fun apparentSymptom(isArabic: Boolean): String = if (isArabic) apparentSymptomAr else apparentSymptomEn
  fun hiddenRootCause(isArabic: Boolean): String = if (isArabic) hiddenRootCauseAr else hiddenRootCauseEn
  fun firstBenchCheck(isArabic: Boolean): String = if (isArabic) firstBenchCheckAr else firstBenchCheckEn
  fun safetyWarning(isArabic: Boolean): String = if (isArabic) safetyWarningAr else safetyWarningEn
}

object RepairPitfallsCatalog {

  val entries: List<RepairPitfallEntry> = listOf(
    RepairPitfallEntry(
      id = "pitfall_phone_bootloop_sensor_flex",
      category = DeviceCategory.PHONE,
      severity = PitfallSeverity.DIAGNOSTIC_TRAP,
      titleEn = "Boot Loop Blamed on Battery or Firmware",
      titleAr = "إعادة تشغيل متكررة يُظن أنها بطارية أو سوفتوير",
      apparentSymptomEn = "Phone restarts on brand logo or draws brief boot current then resets; swapping battery does not stabilize it.",
      apparentSymptomAr = "الهاتف يعيد التشغيل على الشعار أو يقطع الإقلاع رغم تبديل البطارية.",
      hiddenRootCauseEn = "Shorted or liquid-oxidized earpiece/proximity/ambient-light sensor flex dragging down the I2C bus or 1.8V/3.0V rail.",
      hiddenRootCauseAr = "تلف أو أكسدة في فلاتة السماعة العلوية أو حساس القرب تسحب خط تغذية 1.8V أو مسار I2C.",
      firstBenchCheckEn = "Boot on DC bench supply with front sensor flex disconnected before touching NAND, PMIC, or flashing firmware.",
      firstBenchCheckAr = "جرّب الإقلاع على الباورسبلاي بعد فصل فلاتة الحساسات الأمامية قبل التفكير في التفليش أو المعالج.",
      safetyWarningEn = "Never flash user devices prematurely; paired biometric flexes are serialized and tearing them disables Face ID / True Tone permanently.",
      safetyWarningAr = "لا تقم بمسح بيانات العميل أو التفليش المتسرع؛ فلاتات البصمة والوجه مقترنة باللوحة وتلفها يعطلها نهائياً.",
      tags = listOf("boot loop", "restart", "logo", "battery", "face id", "proximity", "flex", "إقلاع", "ريستارت", "بطارية", "فلاتة"),
    ),
    RepairPitfallEntry(
      id = "pitfall_phone_no_charge_cc_lint",
      category = DeviceCategory.PHONE,
      severity = PitfallSeverity.DIAGNOSTIC_TRAP,
      titleEn = "Slow or Dead Charging Mistaken for Charging IC",
      titleAr = "انقطاع أو بطء الشحن يُظن أنه آي سي شحن",
      apparentSymptomEn = "Device shows 0.00A–0.45A on USB meter or refuses PD fast charging; customer reports 'dead port'.",
      apparentSymptomAr = "الهاتف يسحب أمبير ضعيف أو لا يشحن سريعاً فيُعتقد أن آي سي الشحن تالف.",
      hiddenRootCauseEn = "Compacted pocket lint preventing full plug seating, oxidized CC1/CC2 pins, or a blown TVS surge diode rather than the PMIC.",
      hiddenRootCauseAr = "تراكم وبر مضغوط داخل السوكيت، أو أكسدة أطراف CC1/CC2، أو شورت في دايود الحماية TVS قبل آي سي الشحن.",
      firstBenchCheckEn = "Inspect port under microscope, measure diode-mode readings on VBUS/CC1/CC2/D+/D- before desoldering USB-C or charging IC.",
      firstBenchCheckAr = "افحص السوكيت تحت الميكروسكوب وقِس ممانعة أطراف VBUS و CC1/CC2 وخطوط الداتا قبل فك أي آي سي.",
      safetyWarningEn = "Do not scrape pins with conductive steel tweezers while battery is connected; shorting VBUS to CC pins destroys the PD controller.",
      safetyWarningAr = "لا تنظف السوكيت بجفت معدني والبطارية متصلة؛ تلامس VBUS مع CC يحرق متحكم الشحن فوراً.",
      tags = listOf("charging", "usb-c", "no charge", "port", "tristar", "pmic", "شحن", "سوكيت", "منفذ"),
    ),
    RepairPitfallEntry(
      id = "pitfall_phone_oled_black_after_drop",
      category = DeviceCategory.PHONE,
      severity = PitfallSeverity.HANDLING_CAUTION,
      titleEn = "Black Display with Sound/Haptics After Light Drop",
      titleAr = "شاشة سوداء مع صوت واهتزاز بعد سقوط بسيط",
      apparentSymptomEn = "Glass looks intact externally, phone rings and vibrates, leading technicians to suspect motherboard GPU/display power.",
      apparentSymptomAr = "الزجاج الخارجي سليم والهاتف يرن ويهتز فيُظن أن العطل في البوردة أو مسار الإضاءة.",
      hiddenRootCauseEn = "Micro-fracture in the ultra-thin OLED substrate layer or torn COF bonding beneath the lower bezel.",
      hiddenRootCauseAr = "كسر داخلي دقيق في طبقة الـ OLED المرنة أو انقطاع وصلة COF أسفل الإطار رغم سلامة الزجاج الخارجي.",
      firstBenchCheckEn = "Test with a known-good shop test screen and check display connector rails in diode mode before heating display filters.",
      firstBenchCheckAr = "اختبر بشاشة فحص سليمة وقِس ممانعة كونكتور الشاشة أولاً قبل التسخين على البوردة.",
      safetyWarningEn = "Always disconnect battery before unclipping or seating OLED/LCD FPC connectors to avoid blowing backlight or ELVDD rails.",
      safetyWarningAr = "افصل البطارية دائماً قبل فصل أو تركيب فلاتة الشاشة لتفادي ضرب خطوط الإضاءة أو ELVDD.",
      tags = listOf("black screen", "oled", "display", "no image", "lcd", "drop", "شاشة سوداء", "إضاءة", "بيانات"),
    ),
    RepairPitfallEntry(
      id = "pitfall_phone_swollen_battery_extraction",
      category = DeviceCategory.PHONE,
      severity = PitfallSeverity.HIGH_RISK,
      titleEn = "Prying Swollen or Tightly Glued Lithium Cells",
      titleAr = "خطر ثقب البطارية المنتفخة أو شديدة اللصق أثناء الفك",
      apparentSymptomEn = "Screen lifting, random shutdowns at 30% charge, or stretched adhesive pull-tabs snapping midway.",
      apparentSymptomAr = "ارتفاع الشاشة أو فصل المفاجئ عند 30% أو انقطاع شريط اللصق أثناء إزالة البطارية.",
      hiddenRootCauseEn = "Pouch-cell swelling or strong OEM adhesive traps metal spudgers directly over fragile lithium-ion separator layers and display cables.",
      hiddenRootCauseAr = "انتفاخ خلايا الليثيوم أو اللصق القوي قد يتسبب في انثناء البطارية وملامسة الأداة المعدنية للطبقة الفاصلة.",
      firstBenchCheckEn = "Discharge cell below 25% if safe, apply minimal 99% IPA around edges, and use blunt plastic cards rather than sharp metal tools.",
      firstBenchCheckAr = "أفرغ الشحنة إن أمكن، واستخدم القليل من كحول IPA 99% مع كارت بلاستيك مرن وتجنب الأدوات المعدنية الحادة.",
      safetyWarningEn = "Puncturing a lithium pouch causes immediate thermal runaway, toxic fumes, and fire risk. Keep sand bucket / fire-safe tray clear.",
      safetyWarningAr = "ثقب بطارية الليثيوم يسبب اشتعالاً فورياً وأبخرة سامة؛ أبعد البطاريات المنتفخة عن الحرارة وأدوات الثقب.",
      tags = listOf("battery", "swollen", "fire", "lithium", "adhesive", "بطارية", "انتفاخ", "حريق"),
    ),
    RepairPitfallEntry(
      id = "pitfall_tablet_backlight_hotplug",
      category = DeviceCategory.TABLET,
      severity = PitfallSeverity.HIGH_RISK,
      titleEn = "Dark Display After Reassembly (Blown Backlight Fuse)",
      titleAr = "اختفاء الإضاءة بعد التقفيل (تلف فيوز الإضاءة)",
      apparentSymptomEn = "Faint image visible under flashlight after replacing digitizer or battery; technician assumes replacement LCD is defective.",
      apparentSymptomAr = "الصورة تظهر باهتة تحت الكشاف بعد تغيير التاتش أو البطارية فيُظن أن الشاشة الجديدة تالفة.",
      hiddenRootCauseEn = "Hot-plugging or slightly misaligning the LCD FPC while battery voltage remained live shorted the 18V–25V boost rail and blew the backlight fuse/diode.",
      hiddenRootCauseAr = "تركيب فلاتة الشاشة أو انزلاقها أثناء توصيل البطارية تسبب في قصر خط الرفع وحرق فيوز أو دايود الإضاءة.",
      firstBenchCheckEn = "Check continuity across the backlight fuse near the display FPC and verify 3.8V+ vs boosted anode voltage.",
      firstBenchCheckAr = "افحص اتصال فيوز الإضاءة بجوار كونكتور الشاشة وقِس فولتية الأنود قبل طلب شاشة بديلة.",
      safetyWarningEn = "Never bridge a blown backlight fuse with solder wire—always replace with an appropriately rated SMD fuse after clearing any short.",
      safetyWarningAr = "لا تقم بتوصيل مكان الفيوز بقصدير مباشر؛ استبدله بفيوز SMD مطابق بعد التأكد من عدم وجود شورت.",
      tags = listOf("tablet", "ipad", "backlight", "dim", "fuse", "dark screen", "تابلت", "إضاءة", "فيوز"),
    ),
    RepairPitfallEntry(
      id = "pitfall_laptop_no_power_mosfet",
      category = DeviceCategory.LAPTOP,
      severity = PitfallSeverity.DIAGNOSTIC_TRAP,
      titleEn = "No Power / Blinking Charger LED Blamed on Dead Motherboard",
      titleAr = "انقطاع الباور أو وميض لمبة الشاحن يُظن أنه تلف كامل للوحة",
      apparentSymptomEn = "Laptop shows zero charge LED, or adapter LED shuts off the instant it is plugged in.",
      apparentSymptomAr = "اللابتوب لا يفتح باور أو لمبة الشاحن تنطفئ فور التوصيل باللابتوب.",
      hiddenRootCauseEn = "Single shorted ceramic decoupling capacitor (19V B+ rail) or shorted first/second input MOSFET triggering PSU over-current protection.",
      hiddenRootCauseAr = "مكثف سيراميك تالف على خط الـ 19V B+ أو شورت في أحد موسفتات الدخل يفعّل حماية الشاحن.",
      firstBenchCheckEn = "Measure resistance to ground on the 19V B+ rail and current-sense resistor before condemning the CPU, PCH, or EC.",
      firstBenchCheckAr = "قِس ممانعة خط 19V B+ ومقاومة قياس التيار قبل الحكم بتلف المعالج أو الشريحة الرئيسية.",
      safetyWarningEn = "Never inject high current (>1–2A) directly into an unknown rail without confirming low-voltage secondary rails are not shorted to CPU core.",
      safetyWarningAr = "لا تحقن أمبير مرتفع على خط مجهول قبل التأكد من عدم وجود شورت مباشر نحو تغذية المعالج أو الكروت.",
      tags = listOf("laptop", "no power", "19v", "mosfet", "short", "charger", "لابتوب", "باور", "شورت"),
    ),
    RepairPitfallEntry(
      id = "pitfall_laptop_thermal_shutdown",
      category = DeviceCategory.LAPTOP,
      severity = PitfallSeverity.DIAGNOSTIC_TRAP,
      titleEn = "Random Shutdown Under Load Mistaken for GPU/RAM Failure",
      titleAr = "انطفاء اللابتوب تحت الضغط يُظن أنه تلف كارت شاشة أو رام",
      apparentSymptomEn = "System runs fine at idle for hours, then cuts power abruptly during video calls, gaming, or updates.",
      apparentSymptomAr = "الجهاز يعمل طبيعياً في الخمول ثم يفصل فجأة عند الضغط أو الألعاب أو المكالمات.",
      hiddenRootCauseEn = "Dense 'felt wall' of dust inside exhaust fins, dried pump-out thermal paste, or failed vapor-chamber heatpipe sealing.",
      hiddenRootCauseAr = "تراكم طبقة أتربة مكتومة داخل ريش التبريد أو جفاف المعجون الحراري أو تلف أنبوب التبريد النحاسي.",
      firstBenchCheckEn = "Verify fan RPM feedback, inspect heatsink exhaust fins with fan removed, and feel heatpipe end-to-end temperature balance.",
      firstBenchCheckAr = "تحقق من سرعة المروحة وافحص ريش المشتت بعد فكها وتأكد من توزيع الحرارة بطول أنبوب التبريد.",
      safetyWarningEn = "Hold fan blades still when blowing compressed air; over-spinning an unpowered fan generates back-EMF that can damage fan driver IC.",
      safetyWarningAr = "ثبّت ريش المروحة أثناء التنظيف بالهواء المضغوط لأن دورانها السريع يولد تياراً عكسياً قد يتلف دائرة المروحة.",
      tags = listOf("laptop", "overheating", "shutdown", "fan", "thermal", "حرارة", "انطفاء", "تبريد"),
    ),
    RepairPitfallEntry(
      id = "pitfall_console_hdmi_retimer",
      category = DeviceCategory.CONSOLE,
      severity = PitfallSeverity.HANDLING_CAUTION,
      titleEn = "HDMI Port Looks Clean Yet Displays No Signal",
      titleAr = "منفذ HDMI سليم ظاهرياً ولكن لا توجد صورة",
      apparentSymptomEn = "Console powers to solid white/green light with audio/controller sync, HDMI pins look aligned, yet TV stays 'No Signal'.",
      apparentSymptomAr = "المنصة تعمل بلمبة بيضاء طبيعية وصوت سليم مع ظهور رسالة لا توجد إشارة على الشاشة.",
      hiddenRootCauseEn = "Failed HDMI retimer IC, blown ESD protection diode array behind the connector, or lifted micro-pins invisible without nudging.",
      hiddenRootCauseAr = "تلف آي سي HDMI Retimer أو مصفوفة الحماية ESD خلف السوكيت أو انفصال لحام الأرجل الخلفية الدقيق.",
      firstBenchCheckEn = "Probe each HDMI pin lightly with fine tweezers under magnification and test diode-mode values on TMDS/HPD lines before hot-air work.",
      firstBenchCheckAr = "افحص ثبات كل طرف بدبوس دقيق تحت الميكروسكوب وقِس ممانعة خطوط TMDS و HPD قبل التسخين.",
      safetyWarningEn = "On consoles with liquid-metal TIM, shield surrounding board SMDs completely and contain droplets before tilting or heating the board.",
      safetyWarningAr = "في الأجهزة المزودة بمعدن سائل (Liquid Metal)، اعزل المكونات المحيطة تماماً لتجنب تسرب أي قطرة تسبب قفلة.",
      tags = listOf("console", "hdmi", "ps5", "xbox", "no signal", "retimer", "ألعاب", "بلايستيشن", "إشارة"),
    ),
    RepairPitfallEntry(
      id = "pitfall_appliance_thermal_fuse",
      category = DeviceCategory.APPLIANCE,
      severity = PitfallSeverity.HIGH_RISK,
      titleEn = "Completely Dead Heating Appliance Blamed on Control Board",
      titleAr = "توقف جهاز منزلي حراري كلياً يُظن أنه تلف البوردة",
      apparentSymptomEn = "Kettle, espresso maker, iron, or air fryer shows zero lights and zero heat.",
      apparentSymptomAr = "غلاية أو ماكينة قهوة أو قلاية هوائية فاصلة كهرباء بالكامل بدون أي لمبات.",
      hiddenRootCauseEn = "One-shot thermal cutoff fuse (TCO) tripped due to limescale buildup, jammed fan, or stuck thermostat—replacing the fuse alone will blow again.",
      hiddenRootCauseAr = "انصهار فيوز الأمان الحراري (TCO) بسبب تراكم أملاح أو توقف مروحة أو التصاق ثرموستات.",
      firstBenchCheckEn = "Test continuity across the thermal fuse AND verify thermostat switching / fan rotation / heating element insulation resistance.",
      firstBenchCheckAr = "اختبر اتصال الفيوز الحراري ثم افحص الثرموستات والمروحة وعزل السخان لتحديد سبب السخونة الأصلية.",
      safetyWarningEn = "Always unplug mains AC, discharge large EMI/power capacitors, and never bypass a thermal fuse—it is the primary fire safeguard.",
      safetyWarningAr = "افصل التيار الكهربائي وأفرغ المكثفات أولاً، ويُمنع نهائياً إلغاء أو قصر الفيوز الحراري لأنه خط الأمان ضد الحريق.",
      tags = listOf("appliance", "air fryer", "coffee", "kettle", "thermal fuse", "dead", "أجهزة منزلية", "فيوز حراري", "قلاية"),
    ),
    RepairPitfallEntry(
      id = "pitfall_electronics_backlight_psu",
      category = DeviceCategory.ELECTRONICS,
      severity = PitfallSeverity.HIGH_RISK,
      titleEn = "Standby Blinking Code / Instant Shutoff on Monitors & TVs",
      titleAr = "وميض لمبة الاستعداد في الشاشات والتلفاز",
      apparentSymptomEn = "Monitor or TV clicks or flashes backlight briefly then drops into standby; mainboard often blamed first.",
      apparentSymptomAr = "الشاشة تومض لثانية ثم تفصل إلى وضع الاستعداد فيُشتبه في اللوحة الرئيسية أولاً.",
      hiddenRootCauseEn = "Single open LED in series backlight strip triggering constant-current protection, or high-ESR secondary PSU capacitors drooping under load.",
      hiddenRootCauseAr = "تلف لمبة LED واحدة في مسطرة الإضاءة يفعّل حماية الدائرة، أو جفاف مكثفات دائرة الخرج في الباور.",
      firstBenchCheckEn = "Test LED strips string-by-string with an isolated LED tester and verify standby vs main PSU rail ripple under dummy load.",
      firstBenchCheckAr = "اختبر مساطر الإضاءة بتستر معزول وتحقق من استقرار فولتيات الباور قبل تبديل المين بورد.",
      safetyWarningEn = "Primary bulk capacitors inside AC power supplies retain 300V–400V DC after unplugging. Verify < 5V across the main cap before touching.",
      safetyWarningAr = "مكثف الدخل الرئيسي يحتفظ بشحنة 300–400 فولت حتى بعد فصل الفيشة؛ تأكد من تفريغه وقياسه قبل اللمس.",
      tags = listOf("monitor", "tv", "standby", "led", "power supply", "capacitor", "شاشة", "تلفاز", "مكثف"),
    ),
  )

  fun mapWorkshopCategory(rawCategory: String): DeviceCategory? {
    val normalized = rawCategory.trim().uppercase()
    if (normalized.isEmpty()) return null
    return DeviceCategory.entries.firstOrNull {
      it.name == normalized ||
        it.enLabel.equals(rawCategory.trim(), ignoreCase = true) ||
        it.arLabel == rawCategory.trim()
    }
  }

  fun search(
    query: String = "",
    category: DeviceCategory? = null,
    severity: PitfallSeverity? = null,
  ): List<RepairPitfallEntry> {
    val cleanQuery = query.trim().lowercase()
    return entries.filter { entry ->
      val catOk = category == null || entry.category == category
      val sevOk = severity == null || entry.severity == severity
      val queryOk = cleanQuery.isEmpty() ||
        entry.titleEn.lowercase().contains(cleanQuery) ||
        entry.titleAr.contains(cleanQuery) ||
        entry.apparentSymptomEn.lowercase().contains(cleanQuery) ||
        entry.apparentSymptomAr.contains(cleanQuery) ||
        entry.hiddenRootCauseEn.lowercase().contains(cleanQuery) ||
        entry.hiddenRootCauseAr.contains(cleanQuery) ||
        entry.firstBenchCheckEn.lowercase().contains(cleanQuery) ||
        entry.firstBenchCheckAr.contains(cleanQuery) ||
        entry.safetyWarningEn.lowercase().contains(cleanQuery) ||
        entry.safetyWarningAr.contains(cleanQuery) ||
        entry.tags.any { it.lowercase().contains(cleanQuery) }
      catOk && sevOk && queryOk
    }
  }
}
