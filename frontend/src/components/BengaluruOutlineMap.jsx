import React, { useState } from 'react';
import { MapPin, Navigation, ShieldCheck, Activity, Compass } from 'lucide-react';

const BENGALURU_ZONES = [
  {
    id: 'central',
    name: 'Central Zone',
    short: 'Central',
    x: 250,
    y: 245,
    dept: 'Public Works',
    sla: '98.5%',
    active: 3,
    color: '#6366f1',
  },
  {
    id: 'east',
    name: 'East Zone (Indiranagar / CMH)',
    short: 'Indiranagar',
    x: 320,
    y: 235,
    dept: 'Roads & Public Works',
    sla: '96.2%',
    active: 5,
    color: '#3b82f6',
  },
  {
    id: 'mahadevapura',
    name: 'Mahadevapura (Whitefield Tech Hub)',
    short: 'Whitefield',
    x: 410,
    y: 220,
    dept: 'Electrical & Lighting',
    sla: '94.0%',
    active: 8,
    color: '#8b5cf6',
  },
  {
    id: 'koramangala',
    name: 'South East (Koramangala / HSR)',
    short: 'Koramangala',
    x: 310,
    y: 295,
    dept: 'Sanitation & SWM',
    sla: '97.1%',
    active: 4,
    color: '#10b981',
  },
  {
    id: 'south',
    name: 'South Zone (Jayanagar / Banashankari)',
    short: 'Jayanagar',
    x: 230,
    y: 330,
    dept: 'Water & Drainage (BWSSB)',
    sla: '95.8%',
    active: 6,
    color: '#06b6d4',
  },
  {
    id: 'bommanahalli',
    name: 'Bommanahalli (Electronic City Grid)',
    short: 'Electronic City',
    x: 330,
    y: 390,
    dept: 'Roads & Tech Corridor',
    sla: '93.5%',
    active: 7,
    color: '#f59e0b',
  },
  {
    id: 'west',
    name: 'West Zone (Malleshwaram / Rajajinagar)',
    short: 'Malleshwaram',
    x: 180,
    y: 190,
    dept: 'Public Works & Stormwater',
    sla: '96.9%',
    active: 4,
    color: '#6366f1',
  },
  {
    id: 'north',
    name: 'North Zone (Hebbal / Yelahanka)',
    short: 'Hebbal / Airport Rd',
    x: 245,
    y: 110,
    dept: 'Highways & Drainage',
    sla: '97.4%',
    active: 3,
    color: '#14b8a6',
  },
  {
    id: 'rrnagar',
    name: 'RR Nagar (Mysore Rd Axis)',
    short: 'RR Nagar',
    x: 140,
    y: 300,
    dept: 'Streetlights & Water Grid',
    sla: '95.2%',
    active: 5,
    color: '#ec4899',
  },
];

export const BengaluruOutlineMap = () => {
  const [selectedZone, setSelectedZone] = useState(BENGALURU_ZONES[0]);
  const [hoveredZone, setHoveredZone] = useState(null);

  const active = hoveredZone || selectedZone;

  return (
    <div className="w-full max-w-sm sm:max-w-[400px] mx-auto flex flex-col items-center">
      {/* Map Card */}
      <div className="relative w-full bg-zinc-100/50 dark:bg-white/[0.02] border border-zinc-200/80 dark:border-white/[0.08] rounded-2xl p-3 sm:p-3.5 backdrop-blur-md shadow-xs overflow-hidden">
        {/* Subtle background coordinates grid */}
        <div className="absolute inset-0 bg-grid-pattern opacity-40 pointer-events-none" />

        {/* Header inside map card */}
        <div className="relative z-10 flex items-center justify-between text-xs pb-1.5 border-b border-zinc-200/60 dark:border-white/[0.06]">
          <div className="flex items-center gap-1.5 font-mono text-[10px] text-zinc-600 dark:text-zinc-400">
            <Navigation className="w-3 h-3 text-indigo-500" />
            <span>CITY ZONE MAP</span>
          </div>
          <span className="text-[9px] font-mono px-2 py-0.5 rounded-full bg-zinc-100 dark:bg-white/[0.06] text-zinc-600 dark:text-zinc-400 font-semibold">
            Zones
          </span>
        </div>

        {/* Vector SVG Bengaluru Map */}
        <div className="relative w-full h-[240px] sm:h-[260px] flex items-center justify-center py-1">
          <svg
            viewBox="0 0 500 440"
            className="w-full h-full select-none"
            style={{ filter: 'drop-shadow(0px 8px 24px rgba(0, 0, 0, 0.15))' }}
          >
            <defs>
              {/* Radial glow around center */}
              <radialGradient id="blrGlow" cx="50%" cy="55%" r="45%">
                <stop offset="0%" stopColor="#6366f1" stopOpacity="0.18" />
                <stop offset="60%" stopColor="#6366f1" stopOpacity="0.04" />
                <stop offset="100%" stopColor="#6366f1" stopOpacity="0" />
              </radialGradient>

              {/* Boundary fill gradient */}
              <linearGradient id="blrBoundaryGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stopColor="#6366f1" stopOpacity="0.08" />
                <stop offset="100%" stopColor="#06b6d4" stopOpacity="0.05" />
              </linearGradient>

              {/* Pin glow filter */}
              <filter id="glow">
                <feGaussianBlur stdDeviation="3" result="coloredBlur" />
                <feMerge>
                  <feMergeNode in="coloredBlur" />
                  <feMergeNode in="SourceGraphic" />
                </feMerge>
              </filter>
            </defs>

            {/* Background Ambience Circle */}
            <circle cx="250" cy="245" r="180" fill="url(#blrGlow)" />

            {/* Radar Range Rings */}
            <circle
              cx="250"
              cy="245"
              r="60"
              fill="none"
              stroke="#6366f1"
              strokeWidth="1"
              strokeDasharray="3 3"
              opacity="0.25"
            />
            <circle
              cx="250"
              cy="245"
              r="120"
              fill="none"
              stroke="#6366f1"
              strokeWidth="1"
              strokeDasharray="4 4"
              opacity="0.2"
            />
            <circle
              cx="250"
              cy="245"
              r="175"
              fill="none"
              stroke="#6366f1"
              strokeWidth="1"
              strokeDasharray="4 4"
              opacity="0.15"
            />

            {/* Outer Ring Road (ORR) Arterial Highway Loop */}
            <ellipse
              cx="255"
              cy="250"
              rx="135"
              ry="115"
              fill="none"
              stroke="#6366f1"
              strokeWidth="1.5"
              strokeDasharray="6 4"
              opacity="0.35"
            />

            {/* Main Axis Roads */}
            {/* North-South (Bellary Rd / Hosur Rd) */}
            <path
              d="M 245 40 Q 250 160 250 245 Q 265 330 330 420"
              fill="none"
              stroke="#64748b"
              strokeWidth="1.2"
              opacity="0.28"
            />
            {/* East-West (Old Madras Rd / Magadi Rd) */}
            <path
              d="M 80 230 Q 170 240 250 245 Q 350 240 450 215"
              fill="none"
              stroke="#64748b"
              strokeWidth="1.2"
              opacity="0.28"
            />

            {/* Bengaluru BBMP City Boundary Polygon (Authentic Shape) */}
            <path
              d="M 245 45
                 C 280 50, 310 70, 330 95
                 C 355 120, 390 145, 420 170
                 C 455 200, 465 240, 440 270
                 C 415 300, 390 320, 370 345
                 C 350 375, 340 415, 305 425
                 C 270 435, 235 410, 210 395
                 C 175 375, 140 370, 115 340
                 C 90 310, 85 270, 95 235
                 C 105 200, 125 180, 145 155
                 C 170 120, 185 85, 215 55
                 Z"
              fill="url(#blrBoundaryGrad)"
              stroke="#6366f1"
              strokeWidth="2"
              strokeLinejoin="round"
              className="transition-colors duration-500"
              style={{ filter: 'drop-shadow(0 0 10px rgba(99, 102, 241, 0.25))' }}
            />

            {/* Prominent Lakes (Ulsoor, Bellandur, Sankey, Hebbal) */}
            <ellipse cx="290" cy="235" rx="8" ry="6" fill="#06b6d4" opacity="0.65" title="Ulsoor Lake" />
            <ellipse cx="355" cy="280" rx="14" ry="9" fill="#06b6d4" opacity="0.65" title="Bellandur Lake" />
            <ellipse cx="230" cy="175" rx="6" ry="5" fill="#06b6d4" opacity="0.65" title="Sankey Tank" />
            <ellipse cx="255" cy="130" rx="11" ry="7" fill="#06b6d4" opacity="0.65" title="Hebbal Lake" />

            {/* Interactive Municipal Ward Nodes */}
            {BENGALURU_ZONES.map((zone) => {
              const isSelected = active.id === zone.id;
              return (
                <g
                  key={zone.id}
                  className="cursor-pointer transition-transform duration-200"
                  onMouseEnter={() => setHoveredZone(zone)}
                  onMouseLeave={() => setHoveredZone(null)}
                  onClick={() => setSelectedZone(zone)}
                >
                  {/* Outer pulsating radar ring on active zone */}
                  {isSelected && (
                    <circle
                      cx={zone.x}
                      cy={zone.y}
                      r="16"
                      fill="none"
                      stroke={zone.color}
                      strokeWidth="1.5"
                      opacity="0.8"
                      className="animate-ping"
                    />
                  )}

                  {/* Halo */}
                  <circle
                    cx={zone.x}
                    cy={zone.y}
                    r={isSelected ? 10 : 7}
                    fill={zone.color}
                    opacity={isSelected ? 0.35 : 0.2}
                  />

                  {/* Core Pin Dot */}
                  <circle
                    cx={zone.x}
                    cy={zone.y}
                    r={isSelected ? 5 : 3.5}
                    fill={isSelected ? '#ffffff' : zone.color}
                    stroke={zone.color}
                    strokeWidth={isSelected ? '2.5' : '1.5'}
                    filter={isSelected ? 'url(#glow)' : undefined}
                  />

                  {/* Zone Label Text */}
                  <text
                    x={zone.x}
                    y={zone.y - 10}
                    textAnchor="middle"
                    className={`text-[9px] font-mono select-none pointer-events-none transition-all ${
                      isSelected
                        ? 'fill-zinc-950 dark:fill-white font-bold'
                        : 'fill-zinc-600 dark:fill-zinc-400 font-medium'
                    }`}
                  >
                    {zone.short}
                  </text>
                </g>
              );
            })}
          </svg>
        </div>

        {/* Bottom Interactive Telemetry Bar */}
        <div className="relative z-10 mt-1 p-2 rounded-xl bg-white/90 dark:bg-[#14161b]/90 border border-zinc-200/80 dark:border-white/[0.08] backdrop-blur-md flex items-center justify-between gap-2 text-xs">
          <div className="flex items-center gap-1.5 min-w-0">
            <span
              className="w-2 h-2 rounded-full shrink-0"
              style={{ backgroundColor: active.color }}
            />
            <div className="min-w-0">
              <span className="font-bold text-zinc-900 dark:text-zinc-100 block truncate text-[10px]">
                {active.name}
              </span>
              <span className="text-[9px] text-zinc-500 dark:text-zinc-400 truncate block">
                {active.dept}
              </span>
            </div>
          </div>

          <div className="flex items-center gap-2.5 shrink-0">
            <div className="text-right">
              <span className="block text-[9px] text-zinc-400 font-mono leading-none">SLA RATE</span>
              <span className="text-[11px] font-bold font-mono text-emerald-600 dark:text-emerald-400 leading-tight">
                {active.sla}
              </span>
            </div>
            <div className="text-right pl-2 border-l border-zinc-200 dark:border-white/10">
              <span className="block text-[9px] text-zinc-400 font-mono leading-none">CREW TASKS</span>
              <span className="text-[11px] font-bold font-mono text-indigo-600 dark:text-indigo-400 leading-tight">
                {active.active} active
              </span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default BengaluruOutlineMap;
