-- FixFlow Repair Knowledge Base - Structural Taxonomy & License Registry Seed (v1)
-- NOTE: Contains ONLY domain categories, board subsystems, and standard license reference definitions.
-- Contains ZERO fake faults, ZERO fake device models, ZERO unauthorized third-party data.

INSERT OR IGNORE INTO device_categories (id, code, name_en, name_ar, description_en, description_ar, sort_order) VALUES
  (
    'cat_smartphones_tablets',
    'SMARTPHONES_TABLETS',
    'Smartphones & Tablets',
    'الهواتف الذكية والتابلت',
    'Finished consumer and enterprise smartphones, phablets, and tablets.',
    'الهواتف الذكية والأجهزة اللوحية التجارية والاستهلاكية الجاهزة.',
    1
  ),
  (
    'cat_laptops_computers',
    'LAPTOPS_COMPUTERS',
    'Laptops & Desktop Computers',
    'اللابتوبات وأجهزة الكمبيوتر',
    'Finished laptops, ultrabooks, workstations, all-in-one PCs, and desktop motherboards.',
    'أجهزة اللابتوب والمحطات المكتبية واللوحات الأم الجاهزة للكمبيوتر.',
    2
  ),
  (
    'cat_monitors_tvs',
    'MONITORS_TVS',
    'Monitors & Televisions',
    'الشاشات والتلفزيونات',
    'LCD/LED/OLED monitors, commercial displays, and smart televisions.',
    'شاشات العرض وأجهزة التلفاز الذكية بأنواعها (LCD/LED/OLED).',
    3
  ),
  (
    'cat_gaming_consoles',
    'GAMING_CONSOLES',
    'Home Gaming Consoles',
    'أجهزة الألعاب المنزلية',
    'Finished home and handheld commercial gaming consoles and controllers.',
    'منصات ألعاب الفيديو المنزلية والمحمولة التجارية الجاهزة وملحقاتها.',
    4
  ),
  (
    'cat_home_electronics',
    'HOME_ELECTRONICS',
    'Home Electronic Appliances',
    'الأجهزة الإلكترونية المنزلية',
    'Consumer home electronics with control boards and power assemblies (inverters, audio, kitchen appliances).',
    'الأجهزة الإلكترونية المنزلية المزودة بلوحات تحكم وتغذية.',
    5
  ),
  (
    'cat_board_power_ic',
    'BOARD_POWER_IC_SUBSYSTEMS',
    'Board, Power, Charging & Internal ICs',
    'أعطال البوردة والطاقة والشحن والمعالجات',
    'Board-level power rails, charging ICs, PMICs, processors, memory, and internal circuitry of finished devices.',
    'دوائر التغذية والشحن ومنظمات الجهد والمعالجات واللوحات الداخلية للأجهزة الجاهزة.',
    6
  );

INSERT OR IGNORE INTO hardware_subsystems (id, code, name_en, name_ar, description_en, description_ar, sort_order) VALUES
  ('sub_charging_pd', 'CHARGING_PD', 'Charging & USB-PD Circuit', 'دائرة الشحن وبروتوكول PD', 'Charging port, Tristar/Hydra, USB-PD controller, and charge pump IC.', 'مدخل الشحن ومتحكم PD ومنظم الشحن.', 1),
  ('sub_primary_power', 'PRIMARY_POWER_RAIL', 'Primary & Main Power Rails', 'خطوط التغذية الرئيسية', 'Main battery/adapter rail, MOSFET switches, current sensing, and short-to-ground faults.', 'خط التغذية الرئيسي والترانزستورات ومشاكل القصر.', 2),
  ('sub_pmic', 'PMIC', 'Power Management IC (PMIC)', 'آيسي إدارة الطاقة (PMIC)', 'Buck/LDO regulators, power-on sequence, and standby rails.', 'منظمات الجهد وتسلسل الإقلاع وخطوط الاستعداد.', 3),
  ('sub_cpu_soc', 'CPU_AP_SOC', 'Processor / SoC / EC', 'المعالج الرئيسي / المتحكم المدمج', 'Application processor, CPU/GPU SoC, and Embedded Controller (EC/SMC).', 'المعالج المركزي والرقاقة المدمجة والمتحكم الرئيسي.', 4),
  ('sub_gpu_display', 'DISPLAY_BACKLIGHT_GPU', 'Display, Backlight & GPU', 'العرض والإضاءة ومعالج الرسوميات', 'eDP/MIPI lines, backlight driver/boost, T-CON, and HDMI/DP retimer.', 'خطوط الشاشة ودائرة الإضاءة الخلفية ومخرج الصورة.', 5),
  ('sub_storage_ram', 'NAND_STORAGE_RAM', 'Memory & Storage (NAND/SSD/RAM)', 'الذاكرة والتخزين الداخلي', 'NAND flash, UFS/eMMC, NVMe power rail, and soldered DRAM channels.', 'ذاكرة التخزين والرامات المدمجة وتغذيتها.', 6),
  ('sub_rf_connectivity', 'RF_CONNECTIVITY', 'RF, Baseband, Wi-Fi & Bluetooth', 'الشبكة والواي فاي والبلوتوث', 'Baseband PMIC, RF transceiver, PA, Wi-Fi/BT module, and antenna lines.', 'دائرة الشبكة والبيسباند والاتصالات اللاسلكية.', 7),
  ('sub_audio_io', 'AUDIO_CODEC_IO', 'Audio Codec & Peripheral I/O', 'الصوت والمنافذ الطرفية', 'Audio amplifier/codec, USB data controllers, and sensor buses (I2C/SPI).', 'آيسي الصوت ومتحكمات البيانات وناقلات الحساسات.', 8),
  ('sub_thermal_psu', 'THERMAL_PSU_INVERTER', 'PSU, Inverter & Thermal Assembly', 'وحدة الطاقة والإنفرتر والتبريد', 'SMPS switching stage, PFC, inverter drivers, fan PWM, and thermal sensors.', 'وحدة الباور سبلاي ودائرة الإنفرتر والتبريد.', 9);

INSERT OR IGNORE INTO licenses (
  id, code, name_en, name_ar, commercial_use_allowed, attribution_required, share_alike, redistribution_allowed, summary_url, notes
) VALUES
  (
    'lic_cc0',
    'CC0-1.0',
    'Creative Commons Zero v1.0 Universal',
    'مشاع إبداعي صفرية (ملك عام)',
    1, 0, 0, 1,
    'https://creativecommons.org/publicdomain/zero/1.0/',
    'Permits unrestricted commercial use without attribution.'
  ),
  (
    'lic_cc_by_4',
    'CC-BY-4.0',
    'Creative Commons Attribution 4.0 International',
    'المشاع الإبداعي - نسبة المصنف 4.0 (مسموح تجاريًا)',
    1, 1, 0, 1,
    'https://creativecommons.org/licenses/by/4.0/',
    'Permits commercial use with required attribution to original author/source.'
  ),
  (
    'lic_cc_by_sa_4',
    'CC-BY-SA-4.0',
    'Creative Commons Attribution-ShareAlike 4.0 International',
    'المشاع الإبداعي - نسبة المصنف والمشاركة بالمثل 4.0',
    1, 1, 1, 1,
    'https://creativecommons.org/licenses/by-sa/4.0/',
    'Permits commercial use; derivative compilations require attribution and ShareAlike compliance.'
  ),
  (
    'lic_public_domain',
    'PUBLIC-DOMAIN',
    'Public Domain / No Copyright Restrictions',
    'ملكية عامة بدون قيود نشر',
    1, 0, 0, 1,
    '',
    'Verified public domain technical reference.'
  ),
  (
    'lic_oem_commercial',
    'OEM-COMMERCIAL-AUTHORIZED',
    'OEM / Publisher Written Commercial Authorization',
    'تفويض تجاري رسمي من الشركة المصنعة أو الناشر',
    1, 1, 0, 0,
    '',
    'Direct commercial agreement or OEM repair partner license.'
  ),
  (
    'lic_internal_workshop',
    'INTERNAL-WORKSHOP-ORIGINAL',
    'Original In-House Workshop Engineering Documentation',
    'توثيق هندسي أصلي مملوك لفريق العمل',
    1, 0, 0, 1,
    '',
    'Original diagnostic/repair knowledge authored internally.'
  ),
  (
    'lic_non_commercial_restricted',
    'CC-BY-NC-RESTRICTED',
    'Non-Commercial / Restricted Copyright (Blocked from Commercial KB)',
    'غير تجاري أو محمي بحقوق نشر (محظور من الاستخدام التجاري)',
    0, 1, 0, 0,
    '',
    'Kept in registry ONLY so rejection/blocking triggers reject non-commercial records cleanly.'
  );

INSERT OR IGNORE INTO schema_migrations (version, name) VALUES (2, '002_seed_taxonomy');
