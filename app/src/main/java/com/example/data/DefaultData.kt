package com.example.data

import kotlin.random.Random

object DefaultData {
    const val STANDARD_GRAVITY = 9.80665

    val THEMES: List<ThemeMeta> = listOf(
        ThemeMeta(ThemeId.OBSIDIAN, "Obsidian", "dark", 0xFF13161D, 0xFFF97316),
        ThemeMeta(ThemeId.MIDNIGHT, "Midnight", "dark", 0xFF0C1425, 0xFF38BDF8),
        ThemeMeta(ThemeId.OLED, "OLED Black", "dark", 0xFF000000, 0xFF3B82F6),
        ThemeMeta(ThemeId.EMERALD, "Emerald Lab", "dark", 0xFF091B1A, 0xFF2DD4BF),
        ThemeMeta(ThemeId.DAYLIGHT, "Daylight", "light", 0xFFFFFFFF, 0xFFEA580C),
        ThemeMeta(ThemeId.PAPER, "Paper", "light", 0xFFF4EEE1, 0xFFB45309)
    )

    fun makeId(prefix: String = "id"): String {
        val ts = System.currentTimeMillis().toString(36)
        val rnd = Random.nextInt(100000, 999999).toString(36)
        return "${prefix}_${ts}_${rnd}"
    }

    fun defaultLibrary(): List<FormulaFolder> = listOf(
        FormulaFolder(
            id = "f_physics",
            name = "Physics (পদার্থবিজ্ঞান)",
            open = true,
            formulas = emptyList(),
            children = listOf(
                FormulaFolder(
                    id = "f_kinematics",
                    name = "Kinematics (প্রাস ও গতিবিদ্যা)",
                    open = true,
                    formulas = listOf(
                        FormulaItem("fm_x", "Horizontal Range at t (x)", "u*t*cos(θ)", true, mapOf("u" to VariableMeta("m/s"), "t" to VariableMeta("s"), "theta" to VariableMeta("deg"))),
                        FormulaItem("fm_y", "Trajectory Height (y)", "X*tan(θ) - (g*X^2)/(2*(u*cos(θ))^2)", false, mapOf("X" to VariableMeta("m"), "u" to VariableMeta("m/s"), "theta" to VariableMeta("deg"))),
                        FormulaItem("fm_t", "Time of Flight (T)", "(2*u*sin(θ))/g", true, mapOf("u" to VariableMeta("m/s"), "theta" to VariableMeta("deg"))),
                        FormulaItem("fm_h", "Maximum Height (H)", "(u^2*sin(θ)^2)/(2*g)", true, mapOf("u" to VariableMeta("m/s"), "theta" to VariableMeta("deg"))),
                        FormulaItem("fm_r", "Range (R)", "(u^2*sin(2*θ))/g", true, mapOf("u" to VariableMeta("m/s"), "theta" to VariableMeta("deg"))),
                        FormulaItem("fm_v1", "Final Velocity (v)", "u + a*t", false, mapOf("u" to VariableMeta("m/s"), "a" to VariableMeta("m/s²"), "t" to VariableMeta("s"))),
                        FormulaItem("fm_v2", "Resultant Velocity (v)", "sqrt((u*cos(θ))^2 + (u*sin(θ) - g*t)^2)", false, mapOf("u" to VariableMeta("m/s"), "theta" to VariableMeta("deg"), "t" to VariableMeta("s")))
                    )
                ),
                FormulaFolder(
                    id = "f_vec_mech",
                    name = "Vector & Mechanics",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_vec_r", "Resultant Force (R)", "sqrt(P^2 + Q^2 + 2*P*Q*cos(α))", true, mapOf("alpha" to VariableMeta("deg"))),
                        FormulaItem("fm_torque", "Torque (τ)", "r*F*sin(θ)", false, mapOf("theta" to VariableMeta("deg"))),
                        FormulaItem("fm_vesc", "Escape Velocity (vₑ)", "sqrt(2*G*M/R)")
                    )
                ),
                FormulaFolder(
                    id = "f_mech",
                    name = "Work, Power & Energy",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_work", "Work (W)", "F*s*cos(θ)", false, mapOf("theta" to VariableMeta("deg"))),
                        FormulaItem("fm_ke", "Kinetic Energy (K)", "0.5*m*v^2"),
                        FormulaItem("fm_pe", "Potential Energy (U)", "m*g*h"),
                        FormulaItem("fm_spring", "Spring Energy (E)", "0.5*k*x^2"),
                        FormulaItem("fm_power", "Power (P)", "W/t"),
                        FormulaItem("fm_f", "Force (F = ma)", "m*a")
                    )
                ),
                FormulaFolder(
                    id = "f_elec",
                    name = "Electricity & Circuits",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_ohm", "Ohm's Law (V)", "I*R"),
                        FormulaItem("fm_par", "Parallel Resistance (Rₚ)", "(R1*R2)/(R1+R2)"),
                        FormulaItem("fm_cap", "Capacitor Energy (E)", "0.5*C*V^2")
                    )
                ),
                FormulaFolder(
                    id = "f_optics",
                    name = "Optics & Waves",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_lens", "Lens Focal Length (f)", "(u*v)/(u+v)"),
                        FormulaItem("fm_snell", "Snell's Law (n)", "sin(A)/sin(B)", false, mapOf("A" to VariableMeta("deg"), "B" to VariableMeta("deg"))),
                        FormulaItem("fm_wave", "Wave Speed (v)", "f*L")
                    )
                ),
                FormulaFolder(
                    id = "f_thermo_mod",
                    name = "Thermo & Modern Physics",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_eff", "Carnot Efficiency (η%)", "(1 - T2/T1)*100"),
                        FormulaItem("fm_photon", "Photon Energy (E)", "h*f"),
                        FormulaItem("fm_debroglie", "de Broglie (λ)", "h/(m*v)")
                    )
                )
            )
        ),
        FormulaFolder(
            id = "f_math",
            name = "Higher Math (উচ্চতর গণিত)",
            open = false,
            children = listOf(
                FormulaFolder(
                    id = "f_math_line",
                    name = "Straight Line & Circle",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_dist", "Distance (d)", "sqrt((x2-x1)^2 + (y2-y1)^2)"),
                        FormulaItem("fm_slope", "Slope (m)", "(y2-y1)/(x2-x1)"),
                        FormulaItem("fm_ptline", "Point to Line (d)", "abs(a*x+b*y+c)/sqrt(a^2+b^2)"),
                        FormulaItem("fm_ca", "Circle Area", "π*r^2")
                    )
                ),
                FormulaFolder(
                    id = "f_math_trig",
                    name = "Trigonometry",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_sine_rule", "Sine Rule (a)", "(b*sin(A))/sin(B)", false, mapOf("A" to VariableMeta("deg"), "B" to VariableMeta("deg"))),
                        FormulaItem("fm_cos_rule", "Cosine Rule (c)", "sqrt(a^2+b^2-2*a*b*cos(C))", false, mapOf("C" to VariableMeta("deg")))
                    )
                ),
                FormulaFolder(
                    id = "f_math_alg",
                    name = "Conics & Algebra",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_disc", "Discriminant (D)", "b^2 - 4*a*c"),
                        FormulaItem("fm_q1", "Quadratic Root (+)", "(-b + sqrt(b^2 - 4*a*c))/(2*a)"),
                        FormulaItem("fm_q2", "Quadratic Root (−)", "(-b - sqrt(b^2 - 4*a*c))/(2*a)"),
                        FormulaItem("fm_ap", "AP nth Term (Tₙ)", "a + (n-1)*d"),
                        FormulaItem("fm_gp", "GP Sum (Sₙ)", "a*(1-r^n)/(1-r)")
                    )
                )
            )
        ),
        FormulaFolder(
            id = "f_chem",
            name = "Chemistry (রসায়ন)",
            open = false,
            children = listOf(
                FormulaFolder(
                    id = "f_chem_gas",
                    name = "Physical & Gas Laws",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_ig", "Ideal Gas Law (P)", "(n*R*T)/V"),
                        FormulaItem("fm_cgas", "Combined Gas", "(P1*V1)/T1"),
                        FormulaItem("fm_vrms", "RMS Speed (v_rms)", "sqrt((3*R*T)/M)"),
                        FormulaItem("fm_dil", "Dilution (S₂)", "(S1*V1)/V2"),
                        FormulaItem("fm_mol", "Molarity (M)", "n/V")
                    )
                ),
                FormulaFolder(
                    id = "f_chem_ph",
                    name = "pH & Electrochemistry",
                    open = false,
                    formulas = listOf(
                        FormulaItem("fm_ph", "pH", "-log(H)", true),
                        FormulaItem("fm_poh", "pOH", "14 - pH"),
                        FormulaItem("fm_faraday", "Faraday's Law (W)", "Z*I*t")
                    )
                )
            )
        ),
        FormulaFolder(
            id = "f_custom",
            name = "Custom Formulas",
            open = true
        )
    )

    fun defaultUnitFolders(): List<UnitFolder> = listOf(
        UnitFolder(
            id = "u_length",
            name = "Length",
            open = true,
            items = listOf(
                UnitItem("uc_kmm", "km", "m", "x * 1000", true),
                UnitItem("uc_mkm", "m", "km", "x / 1000"),
                UnitItem("uc_inm", "in", "m", "x * 0.0254", true),
                UnitItem("uc_incm", "in", "cm", "x * 2.54"),
                UnitItem("uc_cmm", "cm", "m", "x / 100"),
                UnitItem("uc_mmm", "mm", "m", "x / 1000"),
                UnitItem("uc_ftm", "ft", "m", "x * 0.3048"),
                UnitItem("uc_mft", "m", "ft", "x / 0.3048"),
                UnitItem("uc_mikm", "mi", "km", "x * 1.609344")
            )
        ),
        UnitFolder(
            id = "u_speed",
            name = "Speed",
            open = true,
            items = listOf(
                UnitItem("uc_kmhms", "km/h", "m/s", "x / 3.6", true),
                UnitItem("uc_mskmh", "m/s", "km/h", "x * 3.6"),
                UnitItem("uc_mphms", "mph", "m/s", "x * 0.44704"),
                UnitItem("uc_mphkmh", "mph", "km/h", "x * 1.609344")
            )
        ),
        UnitFolder(
            id = "u_mass",
            name = "Mass",
            open = false,
            items = listOf(
                UnitItem("uc_gkg", "g", "kg", "x / 1000"),
                UnitItem("uc_kgg", "kg", "g", "x * 1000"),
                UnitItem("uc_lbkg", "lb", "kg", "x * 0.45359237"),
                UnitItem("uc_ozg", "oz", "g", "x * 28.349523"),
                UnitItem("uc_tkg", "ton", "kg", "x * 1000")
            )
        ),
        UnitFolder(
            id = "u_temp",
            name = "Temperature",
            open = false,
            items = listOf(
                UnitItem("uc_ck", "°C", "K", "x + 273.15", true),
                UnitItem("uc_kc", "K", "°C", "x - 273.15"),
                UnitItem("uc_cf", "°C", "°F", "x * 1.8 + 32"),
                UnitItem("uc_fc", "°F", "°C", "(x - 32) / 1.8")
            )
        ),
        UnitFolder(
            id = "u_energy",
            name = "Energy & Power",
            open = false,
            items = listOf(
                UnitItem("uc_evj", "eV", "J", "x * 1.602176634e-19"),
                UnitItem("uc_jev", "J", "eV", "x / 1.602176634e-19"),
                UnitItem("uc_kjj", "kJ", "J", "x * 1000"),
                UnitItem("uc_calj", "cal", "J", "x * 4.184"),
                UnitItem("uc_kwhj", "kWh", "J", "x * 3600000"),
                UnitItem("uc_hpw", "hp", "W", "x * 745.7")
            )
        ),
        UnitFolder(
            id = "u_pressure",
            name = "Pressure",
            open = false,
            items = listOf(
                UnitItem("uc_atmpa", "atm", "Pa", "x * 101325"),
                UnitItem("uc_barpa", "bar", "Pa", "x * 100000"),
                UnitItem("uc_mmhgpa", "mmHg", "Pa", "x * 133.322"),
                UnitItem("uc_psikpa", "psi", "kPa", "x * 6.89476")
            )
        ),
        UnitFolder(
            id = "u_angle_time",
            name = "Angle & Time",
            open = false,
            items = listOf(
                UnitItem("uc_degrad", "deg", "rad", "x * π / 180"),
                UnitItem("uc_raddeg", "rad", "deg", "x * 180 / π"),
                UnitItem("uc_mins", "min", "s", "x * 60"),
                UnitItem("uc_hrs", "hr", "s", "x * 3600"),
                UnitItem("uc_days", "day", "s", "x * 86400")
            )
        ),
        UnitFolder(
            id = "u_custom",
            name = "Custom Conversions",
            open = true
        )
    )

    val SCIENTIFIC_CONSTANTS: List<ConstantItem> = listOf(
        ConstantItem("c_g", "g", "Standard gravity", "g", "9.80665", "m/s²", "Physics"),
        ConstantItem("c_pi", "π", "Pi", "π", "3.14159265", "ratio", "Math"),
        ConstantItem("c_e", "e", "Euler's number", "e", "2.71828183", "base", "Math"),
        ConstantItem("c_phi", "φ", "Golden ratio", "1.6180339887", "1.61803399", "ratio", "Math"),
        ConstantItem("c_c", "c", "Speed of light", "299792458", "2.9979 × 10⁸", "m/s", "Physics"),
        ConstantItem("c_G", "G", "Gravitational constant", "6.6743e-11", "6.6743 × 10⁻¹¹", "N·m²/kg²", "Physics"),
        ConstantItem("c_h", "h", "Planck constant", "6.62607015e-34", "6.6261 × 10⁻³⁴", "J·s", "Physics"),
        ConstantItem("c_e0", "ε₀", "Vacuum permittivity", "8.8541878e-12", "8.8542 × 10⁻¹²", "F/m", "Physics"),
        ConstantItem("c_u0", "μ₀", "Vacuum permeability", "1.256637e-6", "1.2566 × 10⁻⁶", "H/m", "Physics"),
        ConstantItem("c_qe", "e⁻", "Elementary charge", "1.602176634e-19", "1.6022 × 10⁻¹⁹", "C", "Physics"),
        ConstantItem("c_me", "mₑ", "Electron mass", "9.1093837e-31", "9.1094 × 10⁻³¹", "kg", "Physics"),
        ConstantItem("c_R", "R", "Molar gas constant", "8.3144626", "8.31446", "J/(mol·K)", "Chemistry"),
        ConstantItem("c_Na", "Nₐ", "Avogadro constant", "6.02214076e23", "6.0221 × 10²³", "mol⁻¹", "Chemistry"),
        ConstantItem("c_kB", "k_B", "Boltzmann constant", "1.380649e-23", "1.3806 × 10⁻²³", "J/K", "Chemistry"),
        ConstantItem("c_F", "F", "Faraday constant", "96485.3321", "96485.33", "C/mol", "Chemistry"),
        ConstantItem("c_sig", "σ", "Stefan-Boltzmann", "5.6703744e-8", "5.6704 × 10⁻⁸", "W/(m²·K⁴)", "Physics")
    )
}
