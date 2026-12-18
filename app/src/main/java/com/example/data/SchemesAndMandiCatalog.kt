package com.example.data

import com.example.model.GovernmentScheme
import com.example.model.MandiHubInfo

object SchemesAndMandiCatalog {

    val indianStates = listOf(
        "All India",
        "Madhya Pradesh",
        "Maharashtra",
        "Punjab",
        "Uttar Pradesh",
        "Odisha",
        "Karnataka",
        "Tamil Nadu",
        "Gujarat",
        "Rajasthan",
        "Bihar",
        "Andhra Pradesh",
        "Telangana",
        "West Bengal"
    )

    val cropCategories = listOf(
        "All",
        "Grains",
        "Vegetables",
        "Fruits",
        "Pulses",
        "Spices",
        "Oilseeds"
    )

    val schemeCategories = listOf(
        "All",
        "Income Support",
        "Crop Insurance",
        "Irrigation & Water",
        "Credit & Loans",
        "Market & Wholesale",
        "Organic & Soil",
        "Seeds & Equipment"
    )

    val schemes: List<GovernmentScheme> = listOf(
        GovernmentScheme(
            id = "pm_kisan",
            title = "PM-KISAN Samman Nidhi",
            ministryOrDept = "Ministry of Agriculture & Farmers Welfare",
            category = "Income Support",
            stateRegion = "All India",
            subsidySummary = "₹6,000/year direct bank transfer in 3 equal ₹2,000 installments",
            description = "Provides assured annual income support to all landholding farmer families across India to meet agricultural input and household needs.",
            eligibility = listOf(
                "Landholding farmer families with cultivable land records",
                "Aadhaar seeded bank account with active DBT and e-KYC",
                "Excludes institutional landholders and income-tax payers"
            ),
            documentsNeeded = listOf("Aadhaar Card", "Land Ownership Record (Khatauni / 7/12)", "Bank Passbook"),
            howToApply = "Register online via pmkisan.gov.in or visit your nearest Common Service Centre (CSC) / Patwari with land records.",
            officialPortal = "pmkisan.gov.in",
            officialSourceUrl = "https://pmkisan.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        ),
        GovernmentScheme(
            id = "pmfby",
            title = "Pradhan Mantri Fasal Bima Yojana (PMFBY)",
            ministryOrDept = "Ministry of Agriculture & Farmers Welfare",
            category = "Crop Insurance",
            stateRegion = "All India",
            subsidySummary = "Max 2% Kharif, 1.5% Rabi & 5% commercial crop premium; Govt pays remaining",
            description = "Comprehensive crop insurance covering yield losses from drought, flood, hailstorm, pests, and post-harvest cyclone damage.",
            eligibility = listOf(
                "All farmers including sharecroppers and tenant farmers growing notified crops",
                "Enrollment required before seasonal cut-off dates"
            ),
            documentsNeeded = listOf("Aadhaar Card", "Land Record / Tenancy Agreement", "Sowing Certificate", "Bank Account"),
            howToApply = "Enroll via pmfby.gov.in, your cooperative bank, or CSC before seasonal sowing deadline.",
            officialPortal = "pmfby.gov.in",
            officialSourceUrl = "https://pmfby.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        ),
        GovernmentScheme(
            id = "kcc_interest_subvention",
            title = "Kisan Credit Card (KCC) & Interest Subvention",
            ministryOrDept = "NABARD & Dept. of Agriculture",
            category = "Credit & Loans",
            stateRegion = "All India",
            subsidySummary = "Short-term crop loans up to ₹3 Lakh at effective 4% annual interest",
            description = "Timely working capital for seeds, fertilizers, pesticides, and post-harvest expenses with 3% prompt-repayment incentive.",
            eligibility = listOf(
                "Owner cultivators, tenant farmers, oral lessees, and SHGs",
                "Also available for dairy, poultry, and fisheries farmers"
            ),
            documentsNeeded = listOf("Identity & Address Proof", "Land Cultivation Proof", "2 Passport Photos"),
            howToApply = "Apply via Kisan Rin Portal (fasalrin.gov.in) or at any Scheduled Commercial Bank, Regional Rural Bank, or Cooperative Bank branch.",
            officialPortal = "fasalrin.gov.in",
            officialSourceUrl = "https://fasalrin.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        ),
        GovernmentScheme(
            id = "enam_market",
            title = "e-NAM (National Agriculture Market)",
            ministryOrDept = "SFAC / Ministry of Agriculture",
            category = "Market & Wholesale",
            stateRegion = "All India",
            subsidySummary = "Pan-India transparent online Mandi bidding with direct bank settlement",
            description = "Connects APMC Mandis electronically so farmers receive competitive bids from buyers across states without local cartel pressure.",
            eligibility = listOf(
                "Any farmer bringing graded produce to an e-NAM integrated Mandi",
                "Farmer Producer Organizations (FPOs) for farm-gate trading"
            ),
            documentsNeeded = listOf("Aadhaar / Voter ID", "Bank Account & IFSC", "Mobile Number"),
            howToApply = "Register free on enam.gov.in or at your local APMC Mandi e-NAM helpdesk.",
            officialPortal = "enam.gov.in",
            officialSourceUrl = "https://enam.gov.in/web/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = true
        ),
        GovernmentScheme(
            id = "pmksy_drip",
            title = "PM Krishi Sinchayee Yojana (Per Drop More Crop)",
            ministryOrDept = "Dept. of Agriculture & Farmers Welfare",
            category = "Irrigation & Water",
            stateRegion = "All India",
            subsidySummary = "45% to 55%+ subsidy on Drip & Sprinkler micro-irrigation systems",
            description = "Helps farmers save 40–60% irrigation water and boost crop yields using subsidized drip lines and micro-sprinklers.",
            eligibility = listOf(
                "Small and marginal farmers eligible for higher 55% central subsidy (plus state top-ups)",
                "Valid land record with water source availability"
            ),
            documentsNeeded = listOf("Aadhaar Card", "Land Record", "Bank Details", "Micro-Irrigation Vendor Quote"),
            howToApply = "Apply through your State Agriculture / Horticulture DBT Portal or District Horticulture Office.",
            officialPortal = "pmksy.gov.in",
            officialSourceUrl = "https://pmksy.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        ),
        GovernmentScheme(
            id = "pkvy_organic",
            title = "Paramparagat Krishi Vikas Yojana (PKVY)",
            ministryOrDept = "Ministry of Agriculture & Farmers Welfare",
            category = "Organic & Soil",
            stateRegion = "All India",
            subsidySummary = "₹31,500–₹50,000/hectare over 3 years for organic inputs & PGS certification",
            description = "Supports clusters of farmers transitioning to chemical-free organic farming, bio-fertilizer preparation, and direct organic branding.",
            eligibility = listOf(
                "Farmers forming clusters of 20+ hectares (or 20+ farmers)",
                "Commitment to organic practices for 3 years"
            ),
            documentsNeeded = listOf("Cluster Registration Form", "Aadhaar Card", "Land Record"),
            howToApply = "Contact your District Agriculture Officer or Block Krishi Vigyan Kendra (KVK) to join a local PKVY cluster.",
            officialPortal = "pgsindia-ncof.gov.in",
            officialSourceUrl = "https://pgsindia-ncof.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        ),
        GovernmentScheme(
            id = "smam_machinery",
            title = "SMAM Farm Mechanization & Drone Subsidy",
            ministryOrDept = "Ministry of Agriculture & Farmers Welfare",
            category = "Seeds & Equipment",
            stateRegion = "All India",
            subsidySummary = "40%–50% subsidy on tractors, rotavators, harvesters & agri-drones",
            description = "Reduces manual labor cost by subsidizing individual farm implements and Custom Hiring Centres for smallholders.",
            eligibility = listOf(
                "Small, marginal, SC/ST, and women farmers get up to 50% subsidy",
                "FPOs eligible for up to 75%–80% Custom Hiring Centre grants"
            ),
            documentsNeeded = listOf("Aadhaar Card", "Land Record", "Bank Passbook", "Caste Certificate (if applicable)"),
            howToApply = "Apply on agrimachinery.nic.in and select an empaneled equipment manufacturer.",
            officialPortal = "agrimachinery.nic.in",
            officialSourceUrl = "https://agrimachinery.nic.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = true
        ),
        GovernmentScheme(
            id = "mp_kisan_kalyan",
            title = "Mukhyamantri Kisan Kalyan Yojana",
            ministryOrDept = "Govt. of Madhya Pradesh",
            category = "Income Support",
            stateRegion = "Madhya Pradesh",
            subsidySummary = "Extra ₹6,000/year state top-up over PM-KISAN (₹12,000 total/year)",
            description = "Provides additional annual income assistance exclusively to PM-KISAN beneficiary farmers residing in Madhya Pradesh.",
            eligibility = listOf(
                "Resident farmer of Madhya Pradesh already verified under PM-KISAN",
                "Active Aadhaar-linked bank account"
            ),
            documentsNeeded = listOf("PM-KISAN Registration ID", "Samagra ID", "Aadhaar Card"),
            howToApply = "Verify via MP Saara / Patwari portal with your PM-KISAN ID and Samagra ID.",
            officialPortal = "saara.mp.gov.in",
            officialSourceUrl = "https://saara.mp.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = true
        ),
        GovernmentScheme(
            id = "mh_namo_shetkari",
            title = "Namo Shetkari Mahasanman Nidhi & Magel Tyala Shet-Tale",
            ministryOrDept = "Govt. of Maharashtra",
            category = "Income Support",
            stateRegion = "Maharashtra",
            subsidySummary = "₹6,000/year state income boost + up to ₹75,000 farm pond subsidy",
            description = "Doubles annual direct income support for Maharashtra farmers and funds on-farm rainwater harvesting ponds via MahaDBT.",
            eligibility = listOf(
                "Cultivable landholders in Maharashtra registered under PM-KISAN",
                "Separate MahaDBT application for farm pond & solar pump"
            ),
            documentsNeeded = listOf("7/12 Extract & 8A", "Aadhaar Card", "Bank Passbook"),
            howToApply = "Apply on mahadbt.maharashtra.gov.in under Farmer Schemes.",
            officialPortal = "mahadbt.maharashtra.gov.in",
            officialSourceUrl = "https://mahadbt.maharashtra.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = true
        ),
        GovernmentScheme(
            id = "odisha_cm_kisan",
            title = "CM-KISAN (KALIA) Assistance Scheme",
            ministryOrDept = "Govt. of Odisha",
            category = "Income Support",
            stateRegion = "Odisha",
            subsidySummary = "₹4,000/year (Kharif & Rabi) for small farmers; ₹12,500 for landless households",
            description = "Supports small, marginal, and landless agricultural households in Odisha with timely cultivation and livelihood grants.",
            eligibility = listOf(
                "Small & marginal farmers or landless agricultural households in Odisha",
                "Valid Ration Card / Aadhaar"
            ),
            documentsNeeded = listOf("Aadhaar Card", "Ration Card", "Land RoR / Landless Verification", "Bank Account"),
            howToApply = "Submit or update details on cmkisan.odisha.gov.in or at your Gram Panchayat.",
            officialPortal = "cmkisan.odisha.gov.in",
            officialSourceUrl = "https://cmkisan.odisha.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        ),
        GovernmentScheme(
            id = "punjab_pani_bachao",
            title = "Punjab Paddy Diversification & Direct Seeding (DSR) Incentive",
            ministryOrDept = "Dept. of Agriculture, Govt. of Punjab",
            category = "Irrigation & Water",
            stateRegion = "Punjab",
            subsidySummary = "₹1,500/acre incentive for Direct Seeding of Rice (DSR) & crop residue machines",
            description = "Rewards farmers adopting water-saving Direct Seeded Rice and provides up to 50% subsidy on Happy Seeder / Super Seeder.",
            eligibility = listOf(
                "Farmers cultivating rice via DSR method in Punjab",
                "Land verified on Anaaj Kharid / Agri Punjab portal"
            ),
            documentsNeeded = listOf("Aadhaar Card", "Land Jamabandi Record", "Bank Account"),
            howToApply = "Register sowing plots on agri.punjab.gov.in or the state machinery portal before verification window closes.",
            officialPortal = "agri.punjab.gov.in",
            officialSourceUrl = "https://agri.punjab.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        ),
        GovernmentScheme(
            id = "up_kisan_uday",
            title = "UP Solar Pump (PM-KUSUM) & Seed Subsidy DBT",
            ministryOrDept = "Govt. of Uttar Pradesh",
            category = "Irrigation & Water",
            stateRegion = "Uttar Pradesh",
            subsidySummary = "60% subsidy on 2HP–7.5HP solar irrigation pumps + 50% certified seed DBT",
            description = "Cuts diesel irrigation expenses to zero with subsidized solar water pumps and certified high-yield seed reimbursement.",
            eligibility = listOf(
                "Registered farmers on UP Agriculture DBT portal",
                "Existing borewell required for standalone solar pump"
            ),
            documentsNeeded = listOf("UP Kisan Registration Number", "Khatauni", "Aadhaar", "Bank Passbook"),
            howToApply = "Log into pmkusum.up.gov.in (or agriculture.up.gov.in) and book a solar pump token during the district quota window.",
            officialPortal = "pmkusum.up.gov.in",
            officialSourceUrl = "https://pmkusum.up.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = true
        ),
        GovernmentScheme(
            id = "ka_raitha_siri",
            title = "Karnataka Raitha Siri (Millet Promotion) & Krishi Bhagya",
            ministryOrDept = "Dept. of Agriculture, Govt. of Karnataka",
            category = "Organic & Soil",
            stateRegion = "Karnataka",
            subsidySummary = "₹10,000/hectare cash incentive for minor millets + polyhouse/pond subsidy",
            description = "Encourages drought-resilient Ragi, Jowar, Bajra, and Foxtail Millet farming with direct DBT support via FRUITS portal.",
            eligibility = listOf(
                "Farmers registered on Karnataka FRUITS portal growing notified millets",
                "Valid RTC (Pahani) land record"
            ),
            documentsNeeded = listOf("FRUITS ID", "RTC / Pahani", "Aadhaar Card", "Bank Passbook"),
            howToApply = "Register at Raitha Samparka Kendra (RSK) or via fruits.karnataka.gov.in.",
            officialPortal = "raitamitra.karnataka.gov.in",
            officialSourceUrl = "https://raitamitra.karnataka.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        ),
        GovernmentScheme(
            id = "gj_ikhedut",
            title = "Gujarat i-Khedut Tractor, Shade-Net & Tarpaulin Subsidy",
            ministryOrDept = "Govt. of Gujarat",
            category = "Seeds & Equipment",
            stateRegion = "Gujarat",
            subsidySummary = "Up to ₹60,000 tractor subsidy & 50%–75% drip/polyhouse/tarpaulin grant",
            description = "Single-window DBT portal providing direct subsidies for horticulture shade-nets, harvest tarpaulins, and tractors.",
            eligibility = listOf(
                "Farmers holding 7/12 and 8A land records in Gujarat"
            ),
            documentsNeeded = listOf("7/12 & 8A Extract", "Aadhaar Card", "Bank Account"),
            howToApply = "Apply online at ikhedut.gujarat.gov.in and submit signed copy to Gram Sevak.",
            officialPortal = "ikhedut.gujarat.gov.in",
            officialSourceUrl = "https://ikhedut.gujarat.gov.in/",
            lastCheckedDate = "2026-12-17",
            isSourceVerified = false
        )
    )

    val mandiHubs: List<MandiHubInfo> = listOf(
        MandiHubInfo(
            name = "Azadpur APMC Mandi",
            stateRegion = "Uttar Pradesh",
            district = "Delhi NCR",
            keyCrops = "Tomato, Potato, Onion, Apple, Mango, Leafy Greens",
            benchmarkNote = "Asia's largest wholesale fruit & vegetable hub; strong daily buyer volume."
        ),
        MandiHubInfo(
            name = "Lasalgaon APMC",
            stateRegion = "Maharashtra",
            district = "Nashik",
            keyCrops = "Red Onion, Grapes, Pomegranate, Maize",
            benchmarkNote = "India's benchmark price-discovery market for onions & export grapes."
        ),
        MandiHubInfo(
            name = "Vashi APMC Market",
            stateRegion = "Maharashtra",
            district = "Navi Mumbai",
            keyCrops = "Vegetables, Alphonso Mango, Spices, Pulses",
            benchmarkNote = "High-value wholesale terminal connecting Western India farms to retailers."
        ),
        MandiHubInfo(
            name = "Sehore & Indore Krishi Upaj Mandi",
            stateRegion = "Madhya Pradesh",
            district = "Sehore / Indore",
            keyCrops = "Sharbati Wheat, Soybean, Chickpea (Chana), Garlic",
            benchmarkNote = "Premier central India hub for premium wheat, pulses, and oilseeds."
        ),
        MandiHubInfo(
            name = "Khanna & Ludhiana Grain Mandi",
            stateRegion = "Punjab",
            district = "Ludhiana",
            keyCrops = "Basmati Rice, Wheat, Maize, Potato",
            benchmarkNote = "High-throughput grain procurement & Basmati export aggregation center."
        ),
        MandiHubInfo(
            name = "Guntur Mirchi Yard",
            stateRegion = "Andhra Pradesh",
            district = "Guntur",
            keyCrops = "Red Chilli, Turmeric, Cotton, Maize",
            benchmarkNote = "Leading spice wholesale market with e-NAM electronic grading & bidding."
        ),
        MandiHubInfo(
            name = "Unjha APMC Spice Hub",
            stateRegion = "Gujarat",
            district = "Mehsana",
            keyCrops = "Cumin (Jeera), Fennel, Fenugreek, Mustard",
            benchmarkNote = "Global benchmark market for Indian seed spices and oilseeds."
        ),
        MandiHubInfo(
            name = "Yeshwanthpur & Kolar APMC",
            stateRegion = "Karnataka",
            district = "Bengaluru / Kolar",
            keyCrops = "Ragi, Tomato, Coconut, Tur Dal, Groundnut",
            benchmarkNote = "Major southern wholesale market supporting direct FPO and retail buyers."
        ),
        MandiHubInfo(
            name = "Cuttack Malgodown & Sambalpur Mandi",
            stateRegion = "Odisha",
            district = "Cuttack / Sambalpur",
            keyCrops = "Paddy, Green Gram, Mustard, Vegetables",
            benchmarkNote = "Key eastern agricultural trading corridor for grains and pulses."
        )
    )

    data class SeasonalCropGuide(
        val id: String,
        val season: String,
        val cropName: String,
        val sowingMonths: String,
        val harvestMonths: String,
        val waterNeed: String,
        val bestRegions: String,
        val profitTip: String
    )

    val seasonalCrops: List<SeasonalCropGuide> = listOf(
        SeasonalCropGuide(
            id = "kharif_paddy_basmati",
            season = "Kharif",
            cropName = "Basmati & Non-Basmati Paddy",
            sowingMonths = "Jun – Jul",
            harvestMonths = "Oct – Nov",
            waterNeed = "High (DSR saves 25% water)",
            bestRegions = "Punjab, Uttar Pradesh, Odisha, West Bengal",
            profitTip = "Use Direct Seeding (DSR) incentives where available and grade moisture under 14% before Mandi sale."
        ),
        SeasonalCropGuide(
            id = "kharif_soybean",
            season = "Kharif",
            cropName = "Soybean & Tur Dal (Arhar)",
            sowingMonths = "Jun – Jul",
            harvestMonths = "Oct – Dec",
            waterNeed = "Medium (Rain-fed friendly)",
            bestRegions = "Madhya Pradesh, Maharashtra, Karnataka, Rajasthan",
            profitTip = "Intercrop Soybean with Tur (4:2 ratio) to protect soil nitrogen and add pulse income."
        ),
        SeasonalCropGuide(
            id = "kharif_cotton_chilli",
            season = "Kharif",
            cropName = "Cotton & Guntur Red Chilli",
            sowingMonths = "Jun – Aug",
            harvestMonths = "Nov – Feb",
            waterNeed = "Medium (Drip fertigation ideal)",
            bestRegions = "Gujarat, Maharashtra, Andhra Pradesh, Telangana",
            profitTip = "Sun-dry chillies on clean tarpaulin (i-Khedut/PMKSY) to earn Grade-A export pricing."
        ),
        SeasonalCropGuide(
            id = "rabi_wheat",
            season = "Rabi",
            cropName = "Sharbati & Lokwan Wheat",
            sowingMonths = "Nov – Dec",
            harvestMonths = "Mar – Apr",
            waterNeed = "Medium (4–5 critical irrigations)",
            bestRegions = "Madhya Pradesh, Punjab, Uttar Pradesh, Gujarat",
            profitTip = "Direct buyers pay a premium for bold, golden Sharbati grain sorted clean of chaff."
        ),
        SeasonalCropGuide(
            id = "rabi_onion_garlic",
            season = "Rabi",
            cropName = "Red Onion & Garlic",
            sowingMonths = "Oct – Dec",
            harvestMonths = "Feb – Apr",
            waterNeed = "Medium (Drip reduces bulb rot)",
            bestRegions = "Maharashtra, Madhya Pradesh, Gujarat, Karnataka",
            profitTip = "Cure onions in shade for 10 days after harvest to double storage life and sell during higher Mandi rates."
        ),
        SeasonalCropGuide(
            id = "rabi_mustard_chana",
            season = "Rabi",
            cropName = "Mustard & Chickpea (Chana)",
            sowingMonths = "Oct – Nov",
            harvestMonths = "Feb – Mar",
            waterNeed = "Low–Medium (1–2 irrigations)",
            bestRegions = "Rajasthan, Madhya Pradesh, Uttar Pradesh, Bihar",
            profitTip = "High oil-content mustard lots fetch strong direct mill bids at Unjha and central Mandis."
        ),
        SeasonalCropGuide(
            id = "zaid_moong_melon",
            season = "Zaid",
            cropName = "Summer Moong, Cucumber & Muskmelon",
            sowingMonths = "Feb – Apr",
            harvestMonths = "Apr – Jun",
            waterNeed = "Low–Medium (Mulching + Drip)",
            bestRegions = "All India, Uttar Pradesh, Odisha, Gujarat, Tamil Nadu",
            profitTip = "60-day Zaid summer crops build cash flow before Kharif and enrich soil for the next paddy/wheat cycle."
        ),
        SeasonalCropGuide(
            id = "zaid_tomato_okra",
            season = "Zaid",
            cropName = "Tomato, Okra (Bhindi) & Leafy Greens",
            sowingMonths = "Jan – Mar",
            harvestMonths = "Mar – Jun",
            waterNeed = "Medium (Shade-net & drip recommended)",
            bestRegions = "Karnataka, Maharashtra, Tamil Nadu, Telangana, Bihar",
            profitTip = "Harvest early morning and pack in ventilated crates for direct retail & FPO buyers."
        )
    )
}
