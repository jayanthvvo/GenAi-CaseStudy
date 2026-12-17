import React, { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { metadataApi } from '../api/metadataApi';
import { issueApi } from '../api/issueApi';
import { mediaApi } from '../api/mediaApi';
import { IssueMap, findWaterBodyAtCoords } from '../components/IssueMap';
import { DuplicateModal } from '../components/DuplicateModal';
import { ProtectedImage } from '../components/ProtectedImage';
import {
  MapPin, Upload, Navigation, AlertCircle, PlusCircle, CheckCircle2,
  Image as ImageIcon, Trash2, ArrowRight
} from 'lucide-react';

export const ReportIssuePage = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  // Read initial coordinates from URL query if arriving from map click
  const queryLat = searchParams.get('lat') ? parseFloat(searchParams.get('lat')) : 12.9716;
  const queryLng = searchParams.get('lng') ? parseFloat(searchParams.get('lng')) : 77.5946;

  // Form State
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [priority, setPriority] = useState('MEDIUM');
  const [addressText, setAddressText] = useState('');
  const [location, setLocation] = useState({
    lat: !isNaN(queryLat) ? queryLat : 12.9716,
    lng: !isNaN(queryLng) ? queryLng : 77.5946,
  });
  const [uploadedKeys, setUploadedKeys] = useState([]);
  const [imagePreviews, setImagePreviews] = useState([]);

  useEffect(() => {
    const pLat = parseFloat(searchParams.get('lat'));
    const pLng = parseFloat(searchParams.get('lng'));
    if (!isNaN(pLat) && !isNaN(pLng)) {
      setLocation({ lat: pLat, lng: pLng });
    }
  }, [searchParams]);

  // Metadata
  const [categories, setCategories] = useState([]);
  const [loadingMetadata, setLoadingMetadata] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);

  // Duplicate Check Modal State
  const [duplicates, setDuplicates] = useState([]);
  const [showDuplicateModal, setShowDuplicateModal] = useState(false);

  useEffect(() => {
    const fetchCats = async () => {
      try {
        const data = await metadataApi.getCategories();
        setCategories(data || []);
        if (data && data.length > 0) {
          setCategoryId(data[0].id);
          setPriority(data[0].defaultPriority || 'MEDIUM');
        }
      } catch (err) {
        console.error('Failed to load categories:', err);
      } finally {
        setLoadingMetadata(false);
      }
    };
    fetchCats();
  }, []);

  // Update default priority when category changes
  const handleCategoryChange = (e) => {
    const selectedId = e.target.value;
    setCategoryId(selectedId);
    const cat = categories.find((c) => c.id.toString() === selectedId.toString());
    if (cat && cat.defaultPriority) {
      setPriority(cat.defaultPriority);
    }
  };

  // Browser Geolocation (Checking within Bengaluru BBMP bounds)
  const handleUseCurrentLocation = () => {
    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (pos) => {
          const lat = pos.coords.latitude;
          const lng = pos.coords.longitude;
          if (lat < 12.75 || lat > 13.25 || lng < 77.40 || lng > 77.85) {
            setError(
              `Your device location (${lat.toFixed(4)}, ${lng.toFixed(4)}) is outside Bengaluru. City Reporter tickets can only be raised inside Bengaluru municipal boundaries. Please pin a location on the Bengaluru map.`
            );
          } else {
            setError(null);
            setLocation({ lat, lng });
          }
        },
        (err) => {
          setError('Could not retrieve GPS location: ' + err.message);
        }
      );
    }
  };

  // Image Upload Handler
  const handleImageUpload = async (e) => {
    const files = Array.from(e.target.files);
    if (!files.length) return;

    for (const file of files) {
      try {
        const stored = await mediaApi.uploadFile(file);
        setUploadedKeys((prev) => [...prev, stored.fileKey]);
        setImagePreviews((prev) => [...prev, stored.fileUrl]);
      } catch (err) {
        setError(err.response?.data?.message || 'Failed to upload photo');
      }
    }
  };

  const handleRemoveImage = (index) => {
    setUploadedKeys((prev) => prev.filter((_, i) => i !== index));
    setImagePreviews((prev) => prev.filter((_, i) => i !== index));
  };

  const isCategoryIncompatibleWithWater = (category) => {
    if (!category) return false;
    const code = (category.code || '').toUpperCase();
    const name = (category.name || '').toUpperCase();
    const deptCode = (category.department?.code || '').toUpperCase();

    if (deptCode.includes('ROAD') || code.includes('ROAD') || code.includes('POTHOLE') || code.includes('SIDEWALK')) {
      return true;
    }
    if (name.includes('POTHOLE') || name.includes('ROAD') || name.includes('FOOTPATH') || name.includes('SIDEWALK') || name.includes('ASPHALT')) {
      return true;
    }
    if (deptCode.includes('ELEC') || code.includes('LIGHT') || code.includes('POLE') || code.includes('ELEC')) {
      return true;
    }
    if (name.includes('STREETLIGHT') || name.includes('LIGHT') || name.includes('POLE') || name.includes('ELECTRIC')) {
      return true;
    }
    return false;
  };

  // Pre-submission Duplicate Check
  const handleSubmitCheck = async (e) => {
    e.preventDefault();
    setError(null);

    if (!categoryId) {
      setError('Please select an issue category');
      return;
    }

    // Photographic evidence is mandatory
    if (!uploadedKeys || uploadedKeys.length === 0) {
      setError('Photographic evidence is mandatory. Please upload at least one image showing the issue.');
      const evidenceSection = document.getElementById('evidence-section');
      if (evidenceSection) {
        evidenceSection.scrollIntoView({ behavior: 'smooth' });
      }
      return;
    }

    // Enforce that tickets must only be raised inside Bengaluru
    if (
      location.lat < 12.75 ||
      location.lat > 13.25 ||
      location.lng < 77.40 ||
      location.lng > 77.85
    ) {
      setError(
        'The selected location is outside Bengaluru municipal limits (BBMP area). Tickets must only be raised inside Bengaluru (Lat: 12.75 to 13.25, Lon: 77.40 to 77.85). Please click on the map inside Bengaluru.'
      );
      return;
    }

    // Enforce that land-only issues cannot be placed inside water bodies
    const activeLake = findWaterBodyAtCoords(location.lat, location.lng);
    const selectedCat = categories.find((c) => c.id.toString() === categoryId.toString());
    if (activeLake && isCategoryIncompatibleWithWater(selectedCat)) {
      setError(
        `The selected location falls inside ${activeLake.name} (water body). Land-based issues (potholes, damaged footpaths, streetlights) cannot physically exist inside an open lake. If this is water pollution, sewage discharge, or garbage dumping in the lake, please select the Water & Drainage Works or Sanitation category. Otherwise, please move your pin to a road or sidewalk.`
      );
      return;
    }

    try {
      setSubmitting(true);
      // Run Proximity Duplicate Detection (only unresolved issues are valid duplicates)
      const nearbyMatches = await issueApi.checkNearbyDuplicates(
        location.lat,
        location.lng,
        categoryId,
        100.0 // 100 meters radius
      );

      const activeUnresolvedMatches = (nearbyMatches || []).filter(
        (m) => m.status !== 'RESOLVED' && m.status !== 'CLOSED' && m.status !== 'REJECTED'
      );

      if (activeUnresolvedMatches.length > 0) {
        setDuplicates(activeUnresolvedMatches);
        setShowDuplicateModal(true);
        setSubmitting(false);
        return;
      }

      // If no duplicates, submit directly
      await executeIssueCreation();
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to submit issue report');
      setSubmitting(false);
    }
  };

  const executeIssueCreation = async () => {
    setSubmitting(true);
    try {
      const payload = {
        title: title.trim(),
        description: description.trim(),
        categoryId: Number(categoryId),
        priority,
        addressText: addressText.trim() || undefined,
        latitude: location.lat,
        longitude: location.lng,
        attachmentKeys: uploadedKeys,
      };

      const created = await issueApi.createIssue(payload);
      navigate(`/issues/${created.id}`);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to submit issue report');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="max-w-4xl mx-auto px-4 py-8 space-y-8">
      {/* Page Header */}
      <div>
        <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-900 dark:text-slate-100 tracking-tight">
          Report a Public Issue
        </h1>
        <p className="text-xs sm:text-sm text-slate-500 dark:text-slate-400 mt-1">
          Provide issue details, pin GPS coordinates on the city map, and attach photographic proof.
        </p>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-red-50 dark:bg-red-950/60 border border-red-200 dark:border-red-900 flex items-start gap-3 text-xs text-red-700 dark:text-red-300">
          <AlertCircle className="w-4 h-4 shrink-0 text-red-500 mt-0.5" />
          <span>{error}</span>
        </div>
      )}

      <form onSubmit={handleSubmitCheck} className="space-y-6">
        {/* Section 1: Classification & Details */}
        <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-6 shadow-sm space-y-4">
          <h2 className="text-sm font-bold uppercase tracking-wider text-slate-700 dark:text-slate-200 border-b border-slate-100 dark:border-slate-800 pb-2">
            1. Issue Details & Categorization
          </h2>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Category *
              </label>
              <select
                required
                value={categoryId}
                onChange={handleCategoryChange}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 dark:border-slate-700 text-sm bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-sky-500"
              >
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name} (SLA: {c.slaHours}h)
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                Priority
              </label>
              <select
                value={priority}
                onChange={(e) => setPriority(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 dark:border-slate-700 text-sm bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-sky-500"
              >
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
                <option value="CRITICAL">Critical</option>
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Issue Title *
            </label>
            <input
              type="text"
              required
              minLength={5}
              maxLength={200}
              placeholder="e.g. Deep pothole on 4th street corner"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 placeholder-slate-400 dark:placeholder-slate-500 text-sm focus:outline-none focus:ring-2 focus:ring-sky-500"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Description *
            </label>
            <textarea
              required
              rows={4}
              minLength={10}
              placeholder="Provide context, approximate dimensions, and potential hazards to pedestrians or motorists..."
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 placeholder-slate-400 dark:placeholder-slate-500 text-sm focus:outline-none focus:ring-2 focus:ring-sky-500"
            />
          </div>
        </div>

        {/* Section 2: Location & GPS Map */}
        <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-6 shadow-sm space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 border-b border-slate-100 dark:border-slate-800 pb-2">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-700 dark:text-slate-200">
              2. Geographic Location in Bengaluru & Map Pin
            </h2>
            <button
              type="button"
              onClick={handleUseCurrentLocation}
              className="inline-flex items-center gap-1.5 text-xs font-semibold text-sky-600 dark:text-sky-400 hover:text-sky-700 dark:hover:text-sky-300 bg-sky-50 dark:bg-sky-950/60 px-3 py-1.5 rounded-lg border border-sky-100 dark:border-sky-800 transition"
            >
              <Navigation className="w-3.5 h-3.5" />
              Use My Device Location
            </button>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
              Street Address / Landmark (Bengaluru)
            </label>
            <input
              type="text"
              placeholder="e.g. 100 Feet Rd, Indiranagar or 80 Feet Rd, 4th Block, Koramangala"
              value={addressText}
              onChange={(e) => setAddressText(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 placeholder-slate-400 dark:placeholder-slate-500 text-sm focus:outline-none focus:ring-2 focus:ring-sky-500"
            />
          </div>

          <div>
            <span className="text-xs text-slate-500 dark:text-slate-400 block mb-2">
              Click anywhere on the Bengaluru map to place the incident pin:
            </span>
            <IssueMap
              interactivePicker={true}
              selectedPosition={location}
              onLocationSelected={(lat, lng) => setLocation({ lat, lng })}
              height="350px"
              zoom={13}
            />
            <div className="mt-2 text-right text-[11px] font-mono text-slate-500 dark:text-slate-400">
              Selected Bengaluru Coordinates: Lat {location.lat.toFixed(5)}, Lon {location.lng.toFixed(5)}
            </div>

            {/* Water Body Geofence Alert Banner */}
            {(() => {
              const lake = findWaterBodyAtCoords(location.lat, location.lng);
              if (!lake) return null;
              const selectedCat = categories.find((c) => c.id.toString() === categoryId.toString());
              const isIncompatible = isCategoryIncompatibleWithWater(selectedCat);

              if (isIncompatible) {
                return (
                  <div className="mt-2.5 p-3 rounded-xl bg-amber-50 dark:bg-amber-950/60 border border-amber-200 dark:border-amber-800 text-amber-900 dark:text-amber-200 text-xs flex items-start gap-2 shadow-xs">
                    <AlertCircle className="w-4 h-4 text-amber-600 dark:text-amber-400 flex-shrink-0 mt-0.5" />
                    <div>
                      <strong className="font-semibold block text-amber-800 dark:text-amber-300">
                        ⚠️ Water Body Geofence Alert: Pin is inside {lake.name}
                      </strong>
                      <p className="text-amber-700 dark:text-amber-300/90 mt-0.5">
                        Land-based issues (potholes, road damage, streetlights) cannot be placed inside an open water body. If this is water pollution, sewage discharge, or garbage dumping, please switch the category to Water & Drainage Works or Sanitation.
                      </p>
                    </div>
                  </div>
                );
              }

              return (
                <div className="mt-2.5 p-3 rounded-xl bg-sky-50 dark:bg-sky-950/60 border border-sky-200 dark:border-sky-800 text-sky-900 dark:text-sky-200 text-xs flex items-start gap-2 shadow-xs">
                  <span className="text-base leading-none">💧</span>
                  <div>
                    <strong className="font-semibold block text-sky-800 dark:text-sky-300">
                      Inside Water Body: {lake.name}
                    </strong>
                    <p className="text-sky-700 dark:text-sky-300/90 mt-0.5">
                      Coordinates are inside a recognized lake geofence. Valid for reporting water drainage, sewage discharge, or lakebed garbage dumping.
                    </p>
                  </div>
                </div>
              );
            })()}
          </div>
        </div>

        {/* Section 3: Evidence Photos */}
        <div
          id="evidence-section"
          className={`bg-white dark:bg-slate-900 rounded-2xl border p-6 shadow-sm space-y-4 transition ${
            !uploadedKeys || uploadedKeys.length === 0
              ? 'border-slate-200 dark:border-slate-800'
              : 'border-emerald-200 dark:border-emerald-800/60'
          }`}
        >
          <div className="flex items-center justify-between border-b border-slate-100 dark:border-slate-800 pb-2">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-700 dark:text-slate-200 flex items-center gap-1.5">
              3. Photographic Evidence <span className="text-rose-500 font-bold">*</span>
            </h2>
            <span
              className={`text-[11px] font-semibold px-2.5 py-0.5 rounded-full border ${
                uploadedKeys.length > 0
                  ? 'bg-emerald-50 dark:bg-emerald-950/60 border-emerald-200 dark:border-emerald-800 text-emerald-600 dark:text-emerald-400'
                  : 'bg-rose-50 dark:bg-rose-950/60 border-rose-200 dark:border-rose-800 text-rose-600 dark:text-rose-400'
              }`}
            >
              {uploadedKeys.length > 0 ? `✓ ${uploadedKeys.length} photo(s) attached` : 'Mandatory (1+ photo required)'}
            </span>
          </div>

          <div
            className={`border-2 border-dashed rounded-2xl p-6 text-center cursor-pointer transition ${
              uploadedKeys.length === 0
                ? 'border-rose-300 dark:border-rose-800/80 bg-rose-50/20 dark:bg-rose-950/10 hover:border-rose-400'
                : 'border-slate-200 dark:border-slate-700 hover:border-sky-400 dark:hover:border-sky-500 bg-slate-50/50 dark:bg-slate-800/40'
            }`}
          >
            <label className="cursor-pointer block">
              <Upload className={`w-8 h-8 mx-auto mb-2 ${uploadedKeys.length === 0 ? 'text-rose-500' : 'text-sky-600 dark:text-sky-400'}`} />
              <span className="text-xs font-bold text-slate-800 dark:text-slate-200 block">
                Click to upload complaint photos <span className="text-rose-500">*</span>
              </span>
              <span className="text-[11px] text-slate-400 dark:text-slate-500 block mt-0.5">
                PNG, JPG, WebP supported up to 10MB (Mandatory for municipal dispatch verification)
              </span>
              <input
                type="file"
                multiple
                accept="image/*"
                onChange={handleImageUpload}
                className="hidden"
              />
            </label>
          </div>

          {/* Uploaded Thumbnails */}
          {imagePreviews.length > 0 && (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-2">
              {imagePreviews.map((preview, i) => (
                <div key={i} className="relative group rounded-xl overflow-hidden border border-slate-200 dark:border-slate-700 h-28 bg-slate-100 dark:bg-slate-800">
                  <ProtectedImage src={preview} alt="Upload Preview" className="w-full h-full object-cover" />
                  <button
                    type="button"
                    onClick={() => handleRemoveImage(i)}
                    className="absolute top-1.5 right-1.5 p-1 rounded-full bg-red-600 text-white opacity-0 group-hover:opacity-100 transition shadow-sm"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Submit Button */}
        <div className="flex items-center justify-end gap-3 pt-4">
          <button
            type="button"
            onClick={() => navigate('/')}
            className="px-5 py-2.5 rounded-xl border border-slate-200 dark:border-slate-700 text-sm font-semibold text-slate-600 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-slate-800 transition"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={submitting}
            className="flex items-center gap-2 px-6 py-3 rounded-xl bg-sky-600 hover:bg-sky-700 text-white font-bold text-sm shadow-md shadow-sky-600/25 disabled:opacity-50 transition"
          >
            {submitting ? 'Verifying & Submitting...' : 'Submit Issue Report'}
            <ArrowRight className="w-4 h-4" />
          </button>
        </div>
      </form>

      {/* Proximity Duplicate Warning Modal */}
      <DuplicateModal
        isOpen={showDuplicateModal}
        onClose={() => setShowDuplicateModal(false)}
        duplicates={duplicates}
        onProceedAnyway={() => {
          setShowDuplicateModal(false);
          executeIssueCreation();
        }}
      />
    </div>
  );
};
