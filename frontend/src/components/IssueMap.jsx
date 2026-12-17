import React, { useEffect } from 'react';
import { MapContainer, TileLayer, Marker, Popup, Circle, Polygon, Tooltip, useMapEvents, useMap, ZoomControl } from 'react-leaflet';
import L from 'leaflet';
import { Link, useLocation } from 'react-router-dom';
import { StatusBadge } from './StatusBadge';
import { MapPin, Navigation, Compass, Copy, Check, Layers } from 'lucide-react';
import { BENGALURU_BBMP_BOUNDARY, isPointInBengaluru } from '../data/bengaluruBoundary';
import { useAuth } from '../context/AuthContext';

export { BENGALURU_BBMP_BOUNDARY, isPointInBengaluru };

export const BENGALURU_CENTER = [12.9716, 77.5946];

// Canonical Bengaluru Lake & Water Body Geofences
export const BENGALURU_WATER_BODIES = [
  { name: 'Bellandur Lake', lat: 12.9372, lng: 77.6744, radiusMeters: 1100 },
  { name: 'Varthur Lake', lat: 12.9560, lng: 77.7280, radiusMeters: 1000 },
  { name: 'Ulsoor Lake (Halasuru)', lat: 12.9830, lng: 77.6200, radiusMeters: 500 },
  { name: 'Sankey Tank', lat: 13.0070, lng: 77.5740, radiusMeters: 350 },
  { name: 'Agara Lake', lat: 12.9240, lng: 77.6350, radiusMeters: 450 },
  { name: 'Madiwala Lake', lat: 12.9150, lng: 77.6180, radiusMeters: 700 },
  { name: 'Hebbal Lake', lat: 13.0450, lng: 77.5900, radiusMeters: 800 },
  { name: 'Nagavara Lake', lat: 13.0480, lng: 77.6180, radiusMeters: 600 },
  { name: 'Lalbagh Lake', lat: 12.9480, lng: 77.5870, radiusMeters: 320 },
  { name: 'Yediyur Lake', lat: 12.9290, lng: 77.5760, radiusMeters: 250 },
  { name: 'Yelahanka Lake', lat: 13.1000, lng: 77.5950, radiusMeters: 650 },
  { name: 'Jakkur Lake', lat: 13.0780, lng: 77.6080, radiusMeters: 750 },
  { name: 'Kengeri Lake', lat: 12.9130, lng: 77.4820, radiusMeters: 450 },
  { name: 'Rachenahalli Lake', lat: 13.0520, lng: 77.6320, radiusMeters: 500 },
  { name: 'Kaikondrahalli Lake', lat: 12.9120, lng: 77.6780, radiusMeters: 450 },
  { name: 'Kasavanahalli Lake', lat: 12.9030, lng: 77.6830, radiusMeters: 400 },
];

export const calculateDistanceMeters = (lat1, lon1, lat2, lon2) => {
  const R = 6371000;
  const toRad = (d) => (d * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return R * c;
};

export const findWaterBodyAtCoords = (lat, lng) => {
  if (lat == null || lng == null) return null;
  for (const wb of BENGALURU_WATER_BODIES) {
    const dist = calculateDistanceMeters(lat, lng, wb.lat, wb.lng);
    if (dist <= wb.radiusMeters) {
      return { ...wb, distanceFromCenter: Math.round(dist) };
    }
  }
  return null;
};

// Custom SVG map marker generator
const createPinIcon = (color = '#0284c7') => {
  return L.divIcon({
    className: 'custom-pin-icon',
    html: `
      <div style="
        background-color: ${color};
        width: 32px;
        height: 32px;
        border-radius: 50% 50% 50% 0;
        transform: rotate(-45deg);
        display: flex;
        align-items: center;
        justify-content: center;
        box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.35);
        border: 2px solid white;
      ">
        <div style="
          width: 10px;
          height: 10px;
          background: white;
          border-radius: 50%;
          transform: rotate(45deg);
        "></div>
      </div>
    `,
    iconSize: [32, 32],
    iconAnchor: [16, 32],
    popupAnchor: [0, -32],
  });
};

const getStatusColor = (status) => {
  switch (status) {
    case 'REPORTED': return '#3b82f6';
    case 'UNDER_REVIEW': return '#a855f7';
    case 'ASSIGNED': return '#6366f1';
    case 'IN_PROGRESS': return '#f59e0b';
    case 'ON_HOLD': return '#f97316';
    case 'RESOLVED': return '#10b981';
    case 'CLOSED': return '#64748b';
    case 'REJECTED': return '#f43f5e';
    case 'REOPENED': return '#dc2626';
    default: return '#0284c7';
  }
};

// Component to handle map clicks for coordinate selection
const LocationPicker = ({ onLocationSelected }) => {
  useMapEvents({
    click(e) {
      if (onLocationSelected) {
        onLocationSelected(e.latlng.lat, e.latlng.lng);
      }
    },
  });
  return null;
};

const isValidCoords = (lat, lng) =>
  lat != null &&
  lng != null &&
  Number.isFinite(Number(lat)) &&
  Number.isFinite(Number(lng));

// Component to keep map centered when target center changes
const ChangeMapView = ({ center, zoom }) => {
  const map = useMap();
  useEffect(() => {
    if (center && isValidCoords(center[0], center[1])) {
      const targetLat = Number(center[0]);
      const targetLng = Number(center[1]);
      const current = map.getCenter();
      const currentZoom = map.getZoom();
      const targetZoom = zoom || currentZoom;
      if (
        Math.abs(current.lat - targetLat) > 0.0001 ||
        Math.abs(current.lng - targetLng) > 0.0001 ||
        currentZoom !== targetZoom
      ) {
        map.setView([targetLat, targetLng], targetZoom);
      }
    }
  }, [center, zoom, map]);
  return null;
};

// Component to track mouse hover, click, and right-click context menu on map
const MapEventHandler = ({ onHover, onRightClick, isContextMenuOpen, onClick }) => {
  const lastUpdateRef = React.useRef(0);

  useMapEvents({
    mousemove(e) {
      // When context menu popup is open, freeze hover updates to prevent any jitter
      if (isContextMenuOpen) return;

      const now = performance.now();
      if (now - lastUpdateRef.current > 40) {
        lastUpdateRef.current = now;
        if (onHover) {
          onHover({ lat: e.latlng.lat, lng: e.latlng.lng });
        }
      }
    },
    click(e) {
      if (onClick) {
        onClick({ lat: e.latlng.lat, lng: e.latlng.lng });
      }
    },
    contextmenu(e) {
      if (e.originalEvent) {
        e.originalEvent.preventDefault();
        e.originalEvent.stopPropagation();
      }
      if (onRightClick) {
        onRightClick({ lat: e.latlng.lat, lng: e.latlng.lng });
      }
    },
  });
  return null;
};

// Isolated Coordinate Status Bar to prevent re-rendering the whole map and popups on mousemove
const CoordinateStatusBar = React.memo(({ selectedPosition, onRegisterUpdater }) => {
  const [coords, setCoords] = React.useState(null);

  useEffect(() => {
    if (onRegisterUpdater) {
      onRegisterUpdater(setCoords);
    }
  }, [onRegisterUpdater]);

  const activeCoord =
    coords && typeof coords.lat === 'number' && typeof coords.lng === 'number'
      ? coords
      : selectedPosition && typeof selectedPosition.lat === 'number' && typeof selectedPosition.lng === 'number'
      ? selectedPosition
      : null;
  const lake = activeCoord ? findWaterBodyAtCoords(activeCoord.lat, activeCoord.lng) : null;
  const inCity = activeCoord ? isPointInBengaluru(activeCoord.lat, activeCoord.lng) : null;

  return (
    <div className="mt-2 px-3.5 py-2 rounded-xl bg-slate-900 text-slate-200 border border-slate-800 flex items-center justify-between text-xs font-mono shadow-xs">
      <div className="flex items-center space-x-2">
        <MapPin className="w-3.5 h-3.5 text-sky-400 flex-shrink-0" />
        <span className="text-slate-400 font-sans font-medium">Map Coordinates:</span>
        {coords && typeof coords.lat === 'number' && typeof coords.lng === 'number' ? (
          <span className="font-semibold text-emerald-400">
            Latitude: {coords.lat.toFixed(5)}°, Longitude: {coords.lng.toFixed(5)}°
          </span>
        ) : (
          <span className="text-slate-500 italic font-sans text-[11px]">
            Click, hover, or right-click anywhere on map to copy coordinates
          </span>
        )}
      </div>
      <div className="flex items-center gap-2">
        {!activeCoord ? (
          <span className="text-[11px] text-slate-400 font-sans hidden sm:inline">
            🏛️ Bengaluru BBMP Municipal Boundary (~709 km²)
          </span>
        ) : (
          <div className="flex items-center gap-1.5 flex-wrap">
            {lake && (
              <span className="text-[11px] text-cyan-300 font-sans bg-cyan-950/80 px-2 py-0.5 rounded border border-cyan-500/40 flex items-center gap-1">
                <span>💧</span>
                <span>{lake.name}</span>
              </span>
            )}
            <span
              className={`text-[11px] font-sans px-2 py-0.5 rounded border flex items-center gap-1 font-medium ${
                inCity
                  ? 'text-sky-300 bg-sky-950/80 border-sky-500/40'
                  : 'text-amber-300 bg-amber-950/80 border-amber-500/40'
              }`}
            >
              <span>{inCity ? '🏛️' : '⚠️'}</span>
              <span>{inCity ? 'Inside BBMP Limits' : 'Outside BBMP'}</span>
            </span>
          </div>
        )}
        {selectedPosition && isValidCoords(selectedPosition.lat, selectedPosition.lng) && (
          <span className="text-[11px] text-amber-300 font-sans bg-amber-500/10 px-2 py-0.5 rounded border border-amber-500/30 hidden md:inline">
            Selected: {Number(selectedPosition.lat).toFixed(4)}, {Number(selectedPosition.lng).toFixed(4)}
          </span>
        )}
      </div>
    </div>
  );
});

// Button to reset to Bengaluru center
const RecenterButton = ({ onRecenter }) => {
  return (
    <button
      type="button"
      onClick={(e) => {
        e.stopPropagation();
        onRecenter();
      }}
      title="Recenter on Bengaluru City"
      className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-white/95 dark:bg-slate-900/95 backdrop-blur-sm border border-slate-200 dark:border-slate-800 text-xs font-bold text-slate-700 dark:text-slate-200 shadow-md hover:bg-slate-50 dark:hover:bg-slate-800 transition cursor-pointer"
    >
      <Compass className="w-3.5 h-3.5 text-sky-600 dark:text-sky-400" />
      <span className="hidden sm:inline">Recenter Bengaluru</span>
      <span className="sm:hidden">Recenter</span>
    </button>
  );
};

export const IssueMap = ({
  issues = [],
  center = BENGALURU_CENTER,
  zoom = 13,
  interactivePicker = false,
  selectedPosition = null,
  onLocationSelected = null,
  height = '500px',
  defaultShowBoundary = true,
  defaultShowWaterBodies = true,
}) => {
  const { isAuthenticated, isResident } = useAuth();
  const location = useLocation();
  const hasValidSelection =
    selectedPosition && isValidCoords(selectedPosition.lat, selectedPosition.lng);
  const hasValidCenter = center && isValidCoords(center[0], center[1]);
  const effectiveCenter = hasValidSelection
    ? [Number(selectedPosition.lat), Number(selectedPosition.lng)]
    : hasValidCenter
      ? [Number(center[0]), Number(center[1])]
      : BENGALURU_CENTER;

  const [mapCenter, setMapCenter] = React.useState(effectiveCenter);
  const [contextMenuPos, setContextMenuPos] = React.useState(null);
  const [copied, setCopied] = React.useState(false);
  const [copiedContextMenu, setCopiedContextMenu] = React.useState(false);
  const [showBoundary, setShowBoundary] = React.useState(defaultShowBoundary);
  const [showWaterBodies, setShowWaterBodies] = React.useState(defaultShowWaterBodies);
  const [showLayerMenu, setShowLayerMenu] = React.useState(false);
  const lastActiveCoordsRef = React.useRef(null);
  const statusUpdaterRef = React.useRef(null);

  const registerStatusUpdater = React.useCallback((updater) => {
    statusUpdaterRef.current = updater;
  }, []);

  const handleHoverCoords = React.useCallback((coords) => {
    lastActiveCoordsRef.current = coords;
    if (statusUpdaterRef.current) {
      statusUpdaterRef.current(coords);
    }
  }, []);

  useEffect(() => {
    if (selectedPosition && isValidCoords(selectedPosition.lat, selectedPosition.lng)) {
      const next = [Number(selectedPosition.lat), Number(selectedPosition.lng)];
      setMapCenter(next);
      lastActiveCoordsRef.current = { lat: next[0], lng: next[1] };
    } else if (center && isValidCoords(center[0], center[1])) {
      const nextLat = Number(center[0]);
      const nextLng = Number(center[1]);
      setMapCenter((prev) => {
        if (prev && prev[0] === nextLat && prev[1] === nextLng) return prev;
        return [nextLat, nextLng];
      });
    }
  }, [selectedPosition, center]);

  const handleRecenterBengaluru = () => {
    setMapCenter(BENGALURU_CENTER);
  };

  const handleCopyCoordinate = () => {
    const target =
      lastActiveCoordsRef.current ||
      (selectedPosition ? { lat: selectedPosition.lat, lng: selectedPosition.lng } : { lat: mapCenter[0], lng: mapCenter[1] });
    if (!target) return;

    const text = `${target.lat.toFixed(5)}, ${target.lng.toFixed(5)}`;
    navigator.clipboard.writeText(text).then(() => {
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }).catch((err) => {
      console.error('Clipboard copy error:', err);
    });
  };

  return (
    <div className="w-full flex flex-col">
      <div
        style={{ height }}
        onContextMenu={(e) => e.preventDefault()}
        className="w-full rounded-2xl overflow-hidden border border-slate-200 dark:border-slate-800 shadow-sm relative"
      >
        {/* Top Right Controls: Layer toggles and Recenter */}
        <div className="absolute top-3 right-3 z-[1000] flex items-center gap-1.5">
          {/* Layer Toggles (Desktop pill) */}
          <div className="hidden sm:flex items-center gap-1 bg-white/95 dark:bg-slate-900/95 backdrop-blur-sm border border-slate-200 dark:border-slate-800 rounded-xl p-1 shadow-md text-xs font-semibold">
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                setShowBoundary(!showBoundary);
              }}
              title="Highlight BBMP Municipal Boundary Line"
              className={`flex items-center gap-1 px-2.5 py-1 rounded-lg transition cursor-pointer ${
                showBoundary
                  ? 'bg-sky-500/15 text-sky-600 dark:text-sky-400 border border-sky-500/30 font-bold'
                  : 'text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200'
              }`}
            >
              <span>🏛️ Boundary</span>
              {showBoundary && <Check className="w-3 h-3 text-sky-500 inline ml-0.5" />}
            </button>
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                setShowWaterBodies(!showWaterBodies);
              }}
              title="Highlight Bengaluru Lakes / Water Bodies"
              className={`flex items-center gap-1 px-2.5 py-1 rounded-lg transition cursor-pointer ${
                showWaterBodies
                  ? 'bg-cyan-500/15 text-cyan-600 dark:text-cyan-400 border border-cyan-500/30 font-bold'
                  : 'text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200'
              }`}
            >
              <span>💧 Lakes</span>
              {showWaterBodies && <Check className="w-3 h-3 text-cyan-500 inline ml-0.5" />}
            </button>
          </div>

          {/* Mobile Layer Dropdown Toggle */}
          <div className="relative sm:hidden">
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                setShowLayerMenu(!showLayerMenu);
              }}
              className="p-1.5 rounded-xl bg-white/95 dark:bg-slate-900/95 border border-slate-200 dark:border-slate-800 text-slate-700 dark:text-slate-200 shadow-md text-xs font-bold transition flex items-center justify-center w-8 h-8 cursor-pointer"
              title="Toggle Layers"
            >
              <Layers className="w-4 h-4 text-sky-600 dark:text-sky-400" />
            </button>
            {showLayerMenu && (
              <div className="absolute right-0 top-10 w-44 bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-xl p-1.5 flex flex-col gap-1 z-[1001]">
                <button
                  type="button"
                  onClick={() => setShowBoundary(!showBoundary)}
                  className={`flex items-center justify-between px-2.5 py-1.5 rounded-lg text-xs font-semibold ${
                    showBoundary ? 'bg-sky-50 dark:bg-sky-950/40 text-sky-600 dark:text-sky-400' : 'text-slate-600 dark:text-slate-300'
                  }`}
                >
                  <span>🏛️ BBMP Boundary</span>
                  {showBoundary && <Check className="w-3.5 h-3.5" />}
                </button>
                <button
                  type="button"
                  onClick={() => setShowWaterBodies(!showWaterBodies)}
                  className={`flex items-center justify-between px-2.5 py-1.5 rounded-lg text-xs font-semibold ${
                    showWaterBodies ? 'bg-cyan-50 dark:bg-cyan-950/40 text-cyan-600 dark:text-cyan-400' : 'text-slate-600 dark:text-slate-300'
                  }`}
                >
                  <span>💧 Lake Buffers</span>
                  {showWaterBodies && <Check className="w-3.5 h-3.5" />}
                </button>
              </div>
            )}
          </div>

          <RecenterButton onRecenter={handleRecenterBengaluru} />
        </div>

        {/* Top Left Controls: Copy Coordinate Button */}
        <div className="absolute top-3 left-3 z-[1000] flex items-center gap-1.5">
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              handleCopyCoordinate();
            }}
            title="Copy active map coordinates"
            className={`flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-bold transition shadow-md backdrop-blur-sm border cursor-pointer ${
              copied
                ? 'bg-emerald-600 text-white border-emerald-700 ring-2 ring-emerald-300'
                : 'bg-white/95 dark:bg-slate-900/95 text-slate-700 dark:text-slate-200 border-slate-200 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800'
            }`}
          >
            {copied ? (
              <>
                <Check className="w-3.5 h-3.5 text-white" />
                <span>Copied!</span>
              </>
            ) : (
              <>
                <Copy className="w-3.5 h-3.5 text-sky-600 dark:text-sky-400" />
                <span>Copy Coordinates</span>
              </>
            )}
          </button>
        </div>

        <MapContainer
          center={mapCenter}
          zoom={zoom}
          zoomControl={false}
          scrollWheelZoom={true}
          className="h-full w-full"
        >
          <ZoomControl position="bottomright" />
          <ChangeMapView center={mapCenter} zoom={zoom} />
          <MapEventHandler
            onHover={handleHoverCoords}
            onRightClick={(coords) => setContextMenuPos(coords)}
            onClick={!interactivePicker ? (coords) => setContextMenuPos(coords) : undefined}
            isContextMenuOpen={Boolean(contextMenuPos)}
          />

          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
            url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
          />

          {/* Official Bruhat Bengaluru Mahanagara Palike (BBMP) Municipal Boundary Line */}
          {showBoundary && (
            <Polygon
              positions={BENGALURU_BBMP_BOUNDARY}
              pathOptions={{
                color: '#0284c7', // Sky 600 / vibrant civic blue
                weight: 3,
                dashArray: '8, 6', // distinctive official municipal boundary dashed line
                lineCap: 'round',
                lineJoin: 'round',
                fillColor: '#38bdf8',
                fillOpacity: 0.05, // subtle civic zone fill
              }}
            />
          )}

          {/* Bengaluru Water Body / Lake Geofences */}
          {showWaterBodies && BENGALURU_WATER_BODIES.map((lake) => (
            <Circle
              key={lake.name}
              center={[lake.lat, lake.lng]}
              radius={lake.radiusMeters}
              pathOptions={{
                color: '#0284c7',
                fillColor: '#38bdf8',
                fillOpacity: 0.22,
                weight: 1.5,
                dashArray: '4, 4',
              }}
            >
              <Tooltip direction="top" opacity={0.9}>
                <div className="text-xs font-sans">
                  <div className="font-bold text-sky-900 flex items-center gap-1">
                    <span>💧</span> {lake.name}
                  </div>
                  <div className="text-[10px] text-sky-700">Protected Water Body Geofence ({lake.radiusMeters}m)</div>
                </div>
              </Tooltip>
            </Circle>
          ))}

          {interactivePicker && (
            <LocationPicker onLocationSelected={onLocationSelected} />
          )}

          {/* Right-Click / Click Coordinates Popup */}
          {contextMenuPos && typeof contextMenuPos.lat === 'number' && typeof contextMenuPos.lng === 'number' && (
            <Popup
              position={[contextMenuPos.lat, contextMenuPos.lng]}
              autoClose={false}
              closeOnClick={false}
              eventHandlers={{
                remove: () => {
                  setContextMenuPos(null);
                  setCopiedContextMenu(false);
                },
              }}
            >
              <div className="p-1 min-w-[210px] text-xs">
                <div className="flex items-center justify-between pb-1.5 border-b border-slate-200 dark:border-slate-700 mb-2">
                  <span className="font-bold text-slate-800 dark:text-slate-200 flex items-center gap-1.5 text-xs">
                    <MapPin className="w-3.5 h-3.5 text-sky-600 dark:text-sky-400" />
                    <span>Map Coordinates</span>
                  </span>
                  <button
                    onClick={() => {
                      setContextMenuPos(null);
                      setCopiedContextMenu(false);
                    }}
                    className="text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 text-xs font-bold leading-none px-1 cursor-pointer"
                  >
                    ✕
                  </button>
                </div>
                {findWaterBodyAtCoords(contextMenuPos.lat, contextMenuPos.lng) && (
                  <div className="mb-2 px-2 py-1 bg-cyan-50 dark:bg-cyan-950/40 border border-cyan-200 dark:border-cyan-800 rounded text-[11px] text-cyan-800 dark:text-cyan-300 flex items-center gap-1 font-medium">
                    <span>💧</span>
                    <span>Inside <strong>{findWaterBodyAtCoords(contextMenuPos.lat, contextMenuPos.lng).name}</strong></span>
                  </div>
                )}
                <div className="font-mono text-[11px] text-slate-700 dark:text-slate-300 mb-2 bg-slate-50 dark:bg-slate-800/80 p-2 rounded-lg border border-slate-200 dark:border-slate-700">
                  <div>Lat: <strong className="text-slate-900 dark:text-slate-100">{contextMenuPos.lat.toFixed(5)}°</strong></div>
                  <div>Lng: <strong className="text-slate-900 dark:text-slate-100">{contextMenuPos.lng.toFixed(5)}°</strong></div>
                  <div className="mt-1 pt-1 border-t border-slate-200 dark:border-slate-700 flex items-center gap-1 text-[10px]">
                    {isPointInBengaluru(contextMenuPos.lat, contextMenuPos.lng) ? (
                      <span className="text-sky-700 dark:text-sky-400 font-semibold">🏛️ Inside BBMP City Limits</span>
                    ) : (
                      <span className="text-amber-700 dark:text-amber-400 font-semibold">⚠️ Outside BBMP Limits</span>
                    )}
                  </div>
                </div>
                <div className="flex flex-col gap-1.5">
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      const text = `${contextMenuPos.lat.toFixed(5)}, ${contextMenuPos.lng.toFixed(5)}`;
                      navigator.clipboard.writeText(text).then(() => {
                        setCopiedContextMenu(true);
                        setTimeout(() => {
                          setContextMenuPos(null);
                          setCopiedContextMenu(false);
                        }, 900);
                      });
                    }}
                    className={`w-full flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg font-semibold text-xs transition shadow-xs cursor-pointer ${
                      copiedContextMenu
                        ? 'bg-emerald-600 text-white'
                        : 'bg-indigo-600 hover:bg-indigo-700 text-white'
                    }`}
                  >
                    {copiedContextMenu ? (
                      <>
                        <Check className="w-3.5 h-3.5 text-white" />
                        <span>Copied to Clipboard!</span>
                      </>
                    ) : (
                      <>
                        <Copy className="w-3.5 h-3.5 text-white" />
                        <span>Copy Coordinates</span>
                      </>
                    )}
                  </button>

                  {(!isAuthenticated || isResident) && (
                    <Link
                      to={`/report-issue?lat=${contextMenuPos.lat.toFixed(5)}&lng=${contextMenuPos.lng.toFixed(5)}`}
                      className="w-full flex items-center justify-center gap-1.5 px-3 py-1.5 rounded-lg font-semibold text-xs bg-slate-900 hover:bg-slate-800 dark:bg-white dark:hover:bg-slate-100 text-white dark:text-slate-900 transition text-center"
                    >
                      <span>Report Issue Here &rarr;</span>
                    </Link>
                  )}
                </div>
              </div>
            </Popup>
          )}

          {/* Selected coordinate pin for reporting wizard */}
          {selectedPosition && isValidCoords(selectedPosition.lat, selectedPosition.lng) && (
            <Marker
              position={[Number(selectedPosition.lat), Number(selectedPosition.lng)]}
              icon={createPinIcon('#dc2626')}
            >
              <Popup>
                <div className="p-1 text-xs">
                  <strong className="text-rose-600 block mb-0.5">Selected Incident Location</strong>
                  {findWaterBodyAtCoords(Number(selectedPosition.lat), Number(selectedPosition.lng)) && (
                    <div className="mb-1.5 px-2 py-0.5 bg-sky-50 border border-sky-200 rounded text-[10px] text-sky-800 font-semibold flex items-center gap-1">
                      <span>💧</span>
                      <span>Inside {findWaterBodyAtCoords(Number(selectedPosition.lat), Number(selectedPosition.lng)).name}</span>
                    </div>
                  )}
                  <p className="text-slate-500 text-[11px]">
                    Lat: {Number(selectedPosition.lat).toFixed(5)}, Lon: {Number(selectedPosition.lng).toFixed(5)}
                  </p>
                  <p className="text-[10px] font-semibold mt-1 flex items-center gap-1">
                    {isPointInBengaluru(Number(selectedPosition.lat), Number(selectedPosition.lng)) ? (
                      <span className="text-sky-700">🏛️ Inside BBMP Municipal Limit</span>
                    ) : (
                      <span className="text-amber-700">⚠️ Outside BBMP Municipal Limit</span>
                    )}
                  </p>
                </div>
              </Popup>
            </Marker>
          )}

          {/* Issue Pins */}
          {issues.map((issue) => {
            if (issue.latitude == null || issue.longitude == null) return null;
            const lat = typeof issue.latitude === 'number' ? issue.latitude : parseFloat(issue.latitude);
            const lng = typeof issue.longitude === 'number' ? issue.longitude : parseFloat(issue.longitude);
            if (isNaN(lat) || isNaN(lng)) return null;
            const pinColor = getStatusColor(issue.status);

            return (
              <Marker
                key={issue.id}
                position={[lat, lng]}
                icon={createPinIcon(pinColor)}
              >
                <Popup>
                  <div className="p-1 min-w-[220px]">
                    <div className="flex items-center justify-between gap-2 mb-1.5">
                      <span className="text-[10px] font-mono font-semibold text-slate-500">
                        {issue.trackingNumber}
                      </span>
                      <StatusBadge status={issue.status} />
                    </div>
                    <h4 className="text-xs font-bold text-slate-900 mb-1 line-clamp-2">
                      {issue.title}
                    </h4>
                    <p className="text-[11px] text-slate-600 mb-2 truncate">
                      {issue.addressText || `${lat.toFixed(4)}, ${lng.toFixed(4)} (Bengaluru)`}
                    </p>
                    <Link
                      to={`/issues/${issue.id}`}
                      state={{ from: `${location.pathname}${location.search}` }}
                      className="block text-center text-xs font-semibold bg-sky-600 hover:bg-sky-700 text-white py-1.5 px-3 rounded-lg transition shadow-xs"
                    >
                      View Details
                    </Link>
                  </div>
                </Popup>
              </Marker>
            );
          })}
        </MapContainer>
      </div>

      {/* Bottom Coordinate Bar (Isolated component to avoid re-rendering map/popups on hover) */}
      <CoordinateStatusBar
        selectedPosition={selectedPosition}
        onRegisterUpdater={registerStatusUpdater}
      />
    </div>
  );
};
