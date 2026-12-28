import type { ConstantItem, FormulaFolder, ThemeMeta, UnitFolder } from '../types/calculator';

export const STANDARD_GRAVITY = 9.80665;

export const THEMES: ThemeMeta[] = [
  { id: 'obsidian', label: 'Obsidian', mode: 'dark', swatch: '#13161D', accent: '#F97316' },
  { id: 'midnight', label: 'Midnight', mode: 'dark', swatch: '#0C1425', accent: '#38BDF8' },
  { id: 'oled', label: 'OLED Black', mode: 'dark', swatch: '#000000', accent: '#3B82F6' },
  { id: 'emerald', label: 'Emerald Lab', mode: 'dark', swatch: '#091B1A', accent: '#2DD4BF' },
  { id: 'daylight', label: 'Daylight', mode: 'light', swatch: '#FFFFFF', accent: '#EA580C' },
  { id: 'paper', label: 'Paper', mode: 'light', swatch: '#F4EEE1', accent: '#B45309' },
];

export const LIGHT_THEMES = new Set(['daylight', 'paper']);

export const makeId = (prefix = 'id') =>
  `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 7)}`;

export function defaultLibrary(): FormulaFolder[] {
  return [
    {
      id: 'f_physics',
      name: 'Physics (পদার্থবিজ্ঞান)',
      open: true,
      formulas: [],
      children: [
        {
          id: 'f_kinematics',
          name: 'Kinematics (প্রাস ও গতিবিদ্যা)',
          open: true,
          children: [],
          formulas: [
            { id: 'fm_x', name: 'Horizontal Range at t (x)', expr: 'u*t*cos(θ)', fav: true, meta: { u: { unit: 'm/s' }, t: { unit: 's' }, theta: { unit: 'deg' } } },
            { id: 'fm_y', name: 'Trajectory Height (y)', expr: 'X*tan(θ) - (g*X^2)/(2*(u*cos(θ))^2)', fav: false, meta: { X: { unit: 'm' }, u: { unit: 'm/s' }, theta: { unit: 'deg' } } },
            { id: 'fm_t', name: 'Time of Flight (T)', expr: '(2*u*sin(θ))/g', fav: true, meta: { u: { unit: 'm/s' }, theta: { unit: 'deg' } } },
            { id: 'fm_h', name: 'Maximum Height (H)', expr: '(u^2*sin(θ)^2)/(2*g)', fav: true, meta: { u: { unit: 'm/s' }, theta: { unit: 'deg' } } },
            { id: 'fm_r', name: 'Range (R)', expr: '(u^2*sin(2*θ))/g', fav: true, meta: { u: { unit: 'm/s' }, theta: { unit: 'deg' } } },
            { id: 'fm_v1', name: 'Final Velocity (v)', expr: 'u + a*t', fav: false, meta: { u: { unit: 'm/s' }, a: { unit: 'm/s²' }, t: { unit: 's' } } },
            { id: 'fm_v2', name: 'Resultant Velocity (v)', expr: 'sqrt((u*cos(θ))^2 + (u*sin(θ) - g*t)^2)', fav: false, meta: { u: { unit: 'm/s' }, theta: { unit: 'deg' }, t: { unit: 's' } } },
          ],
        },
        {
          id: 'f_vec_mech',
          name: 'Vector & Mechanics',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_vec_r', name: 'Resultant Force (R)', expr: 'sqrt(P^2 + Q^2 + 2*P*Q*cos(α))', fav: true, meta: { alpha: { unit: 'deg' } } },
            { id: 'fm_torque', name: 'Torque (τ)', expr: 'r*F*sin(θ)', fav: false, meta: { theta: { unit: 'deg' } } },
            { id: 'fm_vesc', name: 'Escape Velocity (vₑ)', expr: 'sqrt(2*G*M/R)', fav: false },
          ],
        },
        {
          id: 'f_mech',
          name: 'Work, Power & Energy',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_work', name: 'Work (W)', expr: 'F*s*cos(θ)', fav: false, meta: { theta: { unit: 'deg' } } },
            { id: 'fm_ke', name: 'Kinetic Energy (K)', expr: '0.5*m*v^2', fav: false },
            { id: 'fm_pe', name: 'Potential Energy (U)', expr: 'm*g*h', fav: false },
            { id: 'fm_spring', name: 'Spring Energy (E)', expr: '0.5*k*x^2', fav: false },
            { id: 'fm_power', name: 'Power (P)', expr: 'W/t', fav: false },
            { id: 'fm_f', name: 'Force (F = ma)', expr: 'm*a', fav: false },
          ],
        },
        {
          id: 'f_elec',
          name: 'Electricity & Circuits',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_ohm', name: "Ohm's Law (V)", expr: 'I*R', fav: false },
            { id: 'fm_par', name: 'Parallel Resistance (Rₚ)', expr: '(R1*R2)/(R1+R2)', fav: false },
            { id: 'fm_cap', name: 'Capacitor Energy (E)', expr: '0.5*C*V^2', fav: false },
          ],
        },
        {
          id: 'f_optics',
          name: 'Optics & Waves',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_lens', name: 'Lens Focal Length (f)', expr: '(u*v)/(u+v)', fav: false },
            { id: 'fm_snell', name: "Snell's Law (n)", expr: 'sin(A)/sin(B)', fav: false, meta: { A: { unit: 'deg' }, B: { unit: 'deg' } } },
            { id: 'fm_wave', name: 'Wave Speed (v)', expr: 'f*L', fav: false },
          ],
        },
        {
          id: 'f_thermo_mod',
          name: 'Thermo & Modern Physics',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_eff', name: 'Carnot Efficiency (η%)', expr: '(1 - T2/T1)*100', fav: false },
            { id: 'fm_photon', name: 'Photon Energy (E)', expr: 'h*f', fav: false },
            { id: 'fm_debroglie', name: 'de Broglie (λ)', expr: 'h/(m*v)', fav: false },
          ],
        },
      ],
    },
    {
      id: 'f_math',
      name: 'Higher Math (উচ্চতর গণিত)',
      open: false,
      formulas: [],
      children: [
        {
          id: 'f_math_line',
          name: 'Straight Line & Circle',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_dist', name: 'Distance (d)', expr: 'sqrt((x2-x1)^2 + (y2-y1)^2)', fav: false },
            { id: 'fm_slope', name: 'Slope (m)', expr: '(y2-y1)/(x2-x1)', fav: false },
            { id: 'fm_ptline', name: 'Point to Line (d)', expr: 'abs(a*x+b*y+c)/sqrt(a^2+b^2)', fav: false },
            { id: 'fm_ca', name: 'Circle Area', expr: 'π*r^2', fav: false },
          ],
        },
        {
          id: 'f_math_trig',
          name: 'Trigonometry',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_sine_rule', name: 'Sine Rule (a)', expr: '(b*sin(A))/sin(B)', fav: false, meta: { A: { unit: 'deg' }, B: { unit: 'deg' } } },
            { id: 'fm_cos_rule', name: 'Cosine Rule (c)', expr: 'sqrt(a^2+b^2-2*a*b*cos(C))', fav: false, meta: { C: { unit: 'deg' } } },
          ],
        },
        {
          id: 'f_math_alg',
          name: 'Conics & Algebra',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_disc', name: 'Discriminant (D)', expr: 'b^2 - 4*a*c', fav: false },
            { id: 'fm_q1', name: 'Quadratic Root (+)', expr: '(-b + sqrt(b^2 - 4*a*c))/(2*a)', fav: false },
            { id: 'fm_q2', name: 'Quadratic Root (−)', expr: '(-b - sqrt(b^2 - 4*a*c))/(2*a)', fav: false },
            { id: 'fm_ap', name: 'AP nth Term (Tₙ)', expr: 'a + (n-1)*d', fav: false },
            { id: 'fm_gp', name: 'GP Sum (Sₙ)', expr: 'a*(1-r^n)/(1-r)', fav: false },
          ],
        },
      ],
    },
    {
      id: 'f_chem',
      name: 'Chemistry (রসায়ন)',
      open: false,
      formulas: [],
      children: [
        {
          id: 'f_chem_gas',
          name: 'Physical & Gas Laws',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_ig', name: 'Ideal Gas Law (P)', expr: '(n*R*T)/V', fav: false },
            { id: 'fm_cgas', name: 'Combined Gas', expr: '(P1*V1)/T1', fav: false },
            { id: 'fm_vrms', name: 'RMS Speed (v_rms)', expr: 'sqrt((3*R*T)/M)', fav: false },
            { id: 'fm_dil', name: 'Dilution (S₂)', expr: '(S1*V1)/V2', fav: false },
            { id: 'fm_mol', name: 'Molarity (M)', expr: 'n/V', fav: false },
          ],
        },
        {
          id: 'f_chem_ph',
          name: 'pH & Electrochemistry',
          open: false,
          children: [],
          formulas: [
            { id: 'fm_ph', name: 'pH', expr: '-log(H)', fav: true },
            { id: 'fm_poh', name: 'pOH', expr: '14 - pH', fav: false },
            { id: 'fm_faraday', name: "Faraday's Law (W)", expr: 'Z*I*t', fav: false },
          ],
        },
      ],
    },
    {
      id: 'f_custom',
      name: 'Custom Formulas',
      open: true,
      children: [],
      formulas: [],
    },
  ];
}

export function defaultUnitFolders(): UnitFolder[] {
  return [
    {
      id: 'u_length',
      name: 'Length',
      open: true,
      items: [
        { id: 'uc_kmm', from: 'km', to: 'm', expr: 'x * 1000', fav: true },
        { id: 'uc_mkm', from: 'm', to: 'km', expr: 'x / 1000', fav: false },
        { id: 'uc_inm', from: 'in', to: 'm', expr: 'x * 0.0254', fav: true },
        { id: 'uc_incm', from: 'in', to: 'cm', expr: 'x * 2.54', fav: false },
        { id: 'uc_cmm', from: 'cm', to: 'm', expr: 'x / 100', fav: false },
        { id: 'uc_mmm', from: 'mm', to: 'm', expr: 'x / 1000', fav: false },
        { id: 'uc_ftm', from: 'ft', to: 'm', expr: 'x * 0.3048', fav: false },
        { id: 'uc_mft', from: 'm', to: 'ft', expr: 'x / 0.3048', fav: false },
        { id: 'uc_mikm', from: 'mi', to: 'km', expr: 'x * 1.609344', fav: false },
      ],
    },
    {
      id: 'u_speed',
      name: 'Speed',
      open: true,
      items: [
        { id: 'uc_kmhms', from: 'km/h', to: 'm/s', expr: 'x / 3.6', fav: true },
        { id: 'uc_mskmh', from: 'm/s', to: 'km/h', expr: 'x * 3.6', fav: false },
        { id: 'uc_mphms', from: 'mph', to: 'm/s', expr: 'x * 0.44704', fav: false },
        { id: 'uc_mphkmh', from: 'mph', to: 'km/h', expr: 'x * 1.609344', fav: false },
      ],
    },
    {
      id: 'u_mass',
      name: 'Mass',
      open: false,
      items: [
        { id: 'uc_gkg', from: 'g', to: 'kg', expr: 'x / 1000', fav: false },
        { id: 'uc_kgg', from: 'kg', to: 'g', expr: 'x * 1000', fav: false },
        { id: 'uc_lbkg', from: 'lb', to: 'kg', expr: 'x * 0.45359237', fav: false },
        { id: 'uc_ozg', from: 'oz', to: 'g', expr: 'x * 28.349523', fav: false },
        { id: 'uc_tkg', from: 'ton', to: 'kg', expr: 'x * 1000', fav: false },
      ],
    },
    {
      id: 'u_temp',
      name: 'Temperature',
      open: false,
      items: [
        { id: 'uc_ck', from: '°C', to: 'K', expr: 'x + 273.15', fav: true },
        { id: 'uc_kc', from: 'K', to: '°C', expr: 'x - 273.15', fav: false },
        { id: 'uc_cf', from: '°C', to: '°F', expr: 'x * 1.8 + 32', fav: false },
        { id: 'uc_fc', from: '°F', to: '°C', expr: '(x - 32) / 1.8', fav: false },
      ],
    },
    {
      id: 'u_energy',
      name: 'Energy & Power',
      open: false,
      items: [
        { id: 'uc_evj', from: 'eV', to: 'J', expr: 'x * 1.602176634e-19', fav: false },
        { id: 'uc_jev', from: 'J', to: 'eV', expr: 'x / 1.602176634e-19', fav: false },
        { id: 'uc_kjj', from: 'kJ', to: 'J', expr: 'x * 1000', fav: false },
        { id: 'uc_calj', from: 'cal', to: 'J', expr: 'x * 4.184', fav: false },
        { id: 'uc_kwhj', from: 'kWh', to: 'J', expr: 'x * 3600000', fav: false },
        { id: 'uc_hpw', from: 'hp', to: 'W', expr: 'x * 745.7', fav: false },
      ],
    },
    {
      id: 'u_pressure',
      name: 'Pressure',
      open: false,
      items: [
        { id: 'uc_atmpa', from: 'atm', to: 'Pa', expr: 'x * 101325', fav: false },
        { id: 'uc_barpa', from: 'bar', to: 'Pa', expr: 'x * 100000', fav: false },
        { id: 'uc_mmhgpa', from: 'mmHg', to: 'Pa', expr: 'x * 133.322', fav: false },
        { id: 'uc_psikpa', from: 'psi', to: 'kPa', expr: 'x * 6.89476', fav: false },
      ],
    },
    {
      id: 'u_angle_time',
      name: 'Angle & Time',
      open: false,
      items: [
        { id: 'uc_degrad', from: 'deg', to: 'rad', expr: 'x * π / 180', fav: false },
        { id: 'uc_raddeg', from: 'rad', to: 'deg', expr: 'x * 180 / π', fav: false },
        { id: 'uc_mins', from: 'min', to: 's', expr: 'x * 60', fav: false },
        { id: 'uc_hrs', from: 'hr', to: 's', expr: 'x * 3600', fav: false },
        { id: 'uc_days', from: 'day', to: 's', expr: 'x * 86400', fav: false },
      ],
    },
    {
      id: 'u_custom',
      name: 'Custom Conversions',
      open: true,
      items: [],
    },
  ];
}

export const SCIENTIFIC_CONSTANTS: ConstantItem[] = [
  { id: 'c_g', symbol: 'g', label: 'Standard gravity', insert: 'g', displayValue: '9.80665', unit: 'm/s²', category: 'Physics' },
  { id: 'c_pi', symbol: 'π', label: 'Pi', insert: 'π', displayValue: '3.14159265', unit: 'ratio', category: 'Math' },
  { id: 'c_e', symbol: 'e', label: "Euler's number", insert: 'e', displayValue: '2.71828183', unit: 'base', category: 'Math' },
  { id: 'c_phi', symbol: 'φ', label: 'Golden ratio', insert: '1.6180339887', displayValue: '1.61803399', unit: 'ratio', category: 'Math' },
  { id: 'c_c', symbol: 'c', label: 'Speed of light', insert: '299792458', displayValue: '2.9979 × 10⁸', unit: 'm/s', category: 'Physics' },
  { id: 'c_G', symbol: 'G', label: 'Gravitational constant', insert: '6.6743e-11', displayValue: '6.6743 × 10⁻¹¹', unit: 'N·m²/kg²', category: 'Physics' },
  { id: 'c_h', symbol: 'h', label: 'Planck constant', insert: '6.62607015e-34', displayValue: '6.6261 × 10⁻³⁴', unit: 'J·s', category: 'Physics' },
  { id: 'c_e0', symbol: 'ε₀', label: 'Vacuum permittivity', insert: '8.8541878e-12', displayValue: '8.8542 × 10⁻¹²', unit: 'F/m', category: 'Physics' },
  { id: 'c_u0', symbol: 'μ₀', label: 'Vacuum permeability', insert: '1.256637e-6', displayValue: '1.2566 × 10⁻⁶', unit: 'H/m', category: 'Physics' },
  { id: 'c_qe', symbol: 'e⁻', label: 'Elementary charge', insert: '1.602176634e-19', displayValue: '1.6022 × 10⁻¹⁹', unit: 'C', category: 'Physics' },
  { id: 'c_me', symbol: 'mₑ', label: 'Electron mass', insert: '9.1093837e-31', displayValue: '9.1094 × 10⁻³¹', unit: 'kg', category: 'Physics' },
  { id: 'c_R', symbol: 'R', label: 'Molar gas constant', insert: '8.3144626', displayValue: '8.31446', unit: 'J/(mol·K)', category: 'Chemistry' },
  { id: 'c_Na', symbol: 'Nₐ', label: 'Avogadro constant', insert: '6.02214076e23', displayValue: '6.0221 × 10²³', unit: 'mol⁻¹', category: 'Chemistry' },
  { id: 'c_kB', symbol: 'k_B', label: 'Boltzmann constant', insert: '1.380649e-23', displayValue: '1.3806 × 10⁻²³', unit: 'J/K', category: 'Chemistry' },
  { id: 'c_F', symbol: 'F', label: 'Faraday constant', insert: '96485.3321', displayValue: '96485.33', unit: 'C/mol', category: 'Chemistry' },
  { id: 'c_sig', symbol: 'σ', label: 'Stefan-Boltzmann', insert: '5.6703744e-8', displayValue: '5.6704 × 10⁻⁸', unit: 'W/(m²·K⁴)', category: 'Physics' },
];
