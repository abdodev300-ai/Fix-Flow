# FixFlow Repair Knowledge Base

قاعدة معرفة مستقلة ومتخصصة حصريًا في **تشخيص وصيانة وإصلاح الأجهزة الإلكترونية الجاهزة** (Smartphones/Tablets, Laptops/PCs, Monitors/TVs, Home Gaming Consoles, Home Electronic Appliances, and Board/Power/Charging/IC Subsystems).

> **تنبيه معماري وتجاري مهم:**
> - هذا المشروع **مستقل تمامًا** عن تطبيق FixFlow Android ولا يعدّل Room أو شاشات التطبيق أو ملفات Gradle.
> - **لا يحتوي على أي أعطال أو بيانات وهمية**. الجداول الخاصة بالموديلات والأعطال والوثائق فارغة وجاهزة لاستقبال حزم JSON وأدلة الصيانة والمخططات المرخصة تجاريًا فقط.
> - **نطاق صارم:** يمنع النظام على مستوى SQLite وعلى مستوى محرك الاستيراد إدخال مشاريع الهواة أو لوحات التطوير التعليمية (`Arduino`, `ESP32`, `Raspberry Pi`, `Breadboard`, إلخ).
> - **تتبع المصدر والترخيص:** كل سجل معرفة (عطل، عرض، سبب، فحص، إصلاح، موديل، مخطط) مربوط بجدول `sources` وجدول `licenses` مع حفظ الرابط وتاريخ النشر/الجلب وحالة الترخيص التجاري (`commercial_use_allowed = 1`).

---

## هيكل المشروع (Directory Layout)

```text
fixflow-repair-kb/
├── README.md
├── sql/
│   ├── 001_initial_schema.sql      # مخطط SQLite + FTS5 + قيود النطاق والترخيص
│   └── 002_seed_taxonomy.sql       # تصنيفات الأجهزة، الأنظمة الفرعية، التراخيص المرجعية فقط
├── schemas/
│   ├── kb_bundle.schema.json       # مخطط JSON Schema لحزم المعرفة والأعطال والمصادر
│   └── device_manual.schema.json   # مخطط JSON Schema لأدلة الصيانة والمخططات الفنية
├── templates/
│   ├── kb_bundle.template.json     # قالب JSON فارغ وجاهز لاستقبال حزم الأعطال
│   └── service_manual.template.json# قالب JSON فارغ لتسجيل الأدلة والمخططات
├── data/
│   ├── incoming_json/              # مجلد استقبال ملفات JSON المرخصة تجاريًا
│   ├── manuals_metadata/           # مجلد بيانات أدلة الصيانة
│   └── schematics_metadata/        # مجلد بيانات المخططات وملفات Boardview
├── kb_engine/
│   ├── __init__.py
│   ├── scope_guard.py              # فلتر النطاق الصارم + التحقق من التراخيص التجارية
│   ├── db.py                       # تهيئة SQLite + البحث الفوري FTS5 (عربي/إنجليزي) + الاستعلام
│   ├── ingestor.py                 # التحقق الذري من JSON واستيراده إلى SQLite
│   └── cli.py                      # أداة سطر الأوامر لإدارة القاعدة والبحث والتحقق
└── tests/
    └── test_kb_engine.py           # اختبارات وحدة شاملة للتحقق من الجداول والبحث والحظر
```

---

## أوامر التشغيل السريعة (CLI)

```bash
# 1. إنشاء وتهيئة قاعدة البيانات (بدون بيانات وهمية)
python3 -m kb_engine.cli init --db data/fixflow_kb.sqlite

# 2. التحقق من ملف JSON قبل الاستيراد
python3 -m kb_engine.cli validate --input templates/kb_bundle.template.json

# 3. استيراد حزمة JSON مرخصة تجاريًا
python3 -m kb_engine.cli ingest --db data/fixflow_kb.sqlite --input data/incoming_json/my_verified_bundle.json

# 4. البحث السريع بالعربية أو الإنجليزية
python3 -m kb_engine.cli search --db data/fixflow_kb.sqlite --query "شحن" --lang ar

# 5. عرض إحصائيات القاعدة وتدقيق التراخيص
python3 -m kb_engine.cli stats --db data/fixflow_kb.sqlite
```
