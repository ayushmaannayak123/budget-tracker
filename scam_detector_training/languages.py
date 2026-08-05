"""
Per-language phrase banks used to build code-mixed scam/legit message templates.

IMPORTANT HONESTY NOTE (matches the limitation the source research doc itself flags):
These are LLM-generated transliterations, not native-speaker-verified. Quality/naturalness
will vary by language -- Hindi/Spanish/Portuguese are the most reliable; Arabic (Arabizi-style
transliteration) is the least certain. Treat this as a synthetic seed dataset, and prioritize
native-speaker review before trusting any language's numbers in a real deployment.

Each language bank supplies short connector phrases; the English financial/action terms
(OTP, KYC, UPI, block, refund, verify...) are deliberately left in English in the templates,
matching the real code-mixing pattern described in the source doc: technical/financial
loanwords stay in English even when the surrounding grammar is in the local language.
"""

LANGUAGES = {
    "hi": {  # Hindi (Devanagari, transliterated) -- Indic
        "greeting": "Priya grahak,",
        "urgent": ["turant", "jaldi se", "abhi"],
        "click": "yahan click karein",
        "verify": "verify karein",
        "share": "share karein",
        "warning": "warna aapka account block ho jayega",
        "closing": "dhanyavaad",
        "casual_send": "bhej doonga",
    },
    "bn": {  # Bengali (Bengali script, transliterated) -- Indic
        "greeting": "Priyo grahok,",
        "urgent": ["joruri bhittite", "ekhoni"],
        "click": "ekhane click korun",
        "verify": "verify korun",
        "share": "share korun",
        "warning": "nahole apnar account block hoye jabe",
        "closing": "dhonnobad",
        "casual_send": "pathiye debo",
    },
    "ta": {  # Tamil (Tamil script, transliterated) -- Dravidian
        "greeting": "Anbulla vaadikkaiyaalar,",
        "urgent": ["udanadiyaaga", "ippozhudhu"],
        "click": "inge click pannunga",
        "verify": "verify pannunga",
        "share": "share pannunga",
        "warning": "illana ungal account block aagividum",
        "closing": "nandri",
        "casual_send": "anuppuren",
    },
    "te": {  # Telugu (Telugu script, transliterated) -- Dravidian
        "greeting": "Priyamaina customer,",
        "urgent": ["ventane", "ippude"],
        "click": "ikkada click cheyandi",
        "verify": "verify cheyandi",
        "share": "share cheyandi",
        "warning": "ledante mee account block avutundi",
        "closing": "dhanyavadalu",
        "casual_send": "pampistha",
    },
    "sw": {  # Swahili (Latin script, native) -- Bantu
        "greeting": "Mteja mpendwa,",
        "urgent": ["haraka", "sasa hivi"],
        "click": "bonyeza hapa",
        "verify": "thibitisha",
        "share": "shiriki",
        "warning": "la sivyo akaunti yako itafungwa",
        "closing": "asante",
        "casual_send": "nitatuma",
    },
    "tl": {  # Tagalog (Latin script, native) -- Austronesian
        "greeting": "Mahal na customer,",
        "urgent": ["agad", "ngayon din"],
        "click": "i-click dito",
        "verify": "i-verify",
        "share": "ibahagi",
        "warning": "kundi ma-block ang account mo",
        "closing": "salamat",
        "casual_send": "ipapadala ko",
    },
    "id": {  # Indonesian (Latin script, native) -- Austronesian
        "greeting": "Pelanggan yang terhormat,",
        "urgent": ["segera", "sekarang juga"],
        "click": "klik di sini",
        "verify": "verifikasi",
        "share": "bagikan",
        "warning": "jika tidak akun anda akan diblokir",
        "closing": "terima kasih",
        "casual_send": "akan saya kirim",
    },
    "es": {  # Spanish (Latin script, native) -- Romance
        "greeting": "Estimado cliente,",
        "urgent": ["urgente", "ahora mismo"],
        "click": "haga clic aqui",
        "verify": "verifique",
        "share": "comparta",
        "warning": "de lo contrario su cuenta sera bloqueada",
        "closing": "gracias",
        "casual_send": "lo enviare",
    },
    "pt": {  # Portuguese (Latin script, native) -- Romance
        "greeting": "Prezado cliente,",
        "urgent": ["urgente", "agora mesmo"],
        "click": "clique aqui",
        "verify": "verifique",
        "share": "compartilhe",
        "warning": "caso contrario sua conta sera bloqueada",
        "closing": "obrigado",
        "casual_send": "vou enviar",
    },
    "ru": {  # Russian (Cyrillic, transliterated to Latin) -- Slavic
        "greeting": "Uvazhaemyy klient,",
        "urgent": ["srochno", "pryamo seychas"],
        "click": "nazhmite zdes",
        "verify": "podtverdite",
        "share": "podelites",
        "warning": "inache vash schet budet zablokirovan",
        "closing": "spasibo",
        "casual_send": "otpravlyu",
    },
    "tr": {  # Turkish (Latin script, native) -- Turkic
        "greeting": "Degerli musterimiz,",
        "urgent": ["acilen", "hemen simdi"],
        "click": "buraya tiklayin",
        "verify": "dogrulayin",
        "share": "paylasin",
        "warning": "aksi halde hesabiniz bloke edilecek",
        "closing": "tesekkurler",
        "casual_send": "gonderecegim",
    },
    "ar": {  # Arabic (Arabizi-style transliteration) -- Semitic. Lowest-confidence bank.
        "greeting": "Aziz al-3ameel,",
        "urgent": ["b'sor3a", "alaan"],
        "click": "edghat huna",
        "verify": "tahaqqaq",
        "share": "shareek",
        "warning": "wa illa saytum hazr al-hisab",
        "closing": "shukran",
        "casual_send": "sa ursil",
    },
}
