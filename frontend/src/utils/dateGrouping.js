/**
 * Date Grouping and Timeframe utilities
 * Modeled after Reddit timeframe filters (All Time, Today, This Week, This Month)
 * and Microsoft Teams activity feed grouping (Today, This Week, Earlier This Month, Older).
 */

export const getTimeBucket = (dateString) => {
  if (!dateString) return 'older';
  const itemDate = new Date(dateString);
  if (isNaN(itemDate.getTime())) return 'older';

  const now = new Date();

  // Start of today (00:00:00)
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  if (itemDate >= startOfToday) {
    return 'today';
  }

  // Start of this week (Monday 00:00:00)
  const day = now.getDay();
  const diffToMonday = day === 0 ? 6 : day - 1; // Sunday is 0
  const startOfWeek = new Date(now.getFullYear(), now.getMonth(), now.getDate() - diffToMonday);
  if (itemDate >= startOfWeek) {
    return 'week';
  }

  // Start of this calendar month (1st of month 00:00:00)
  const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1);
  if (itemDate >= startOfMonth) {
    return 'month';
  }

  // Start of this calendar year (Jan 1st 00:00:00)
  const startOfYear = new Date(now.getFullYear(), 0, 1);
  if (itemDate >= startOfYear) {
    return 'year';
  }

  return 'older';
};

/**
 * Filters an array of items by selected timeframe:
 * - 'all': All records
 * - 'today': Created today (from midnight onwards)
 * - 'week': Created this week (from Monday midnight onwards)
 * - 'month': Created this month (from the 1st onwards)
 * - 'year': Created this calendar year (from Jan 1st onwards)
 */
export const filterByTimeframe = (items, timeframe = 'all') => {
  if (!items || !Array.isArray(items)) return [];
  if (timeframe === 'all') return items;

  const now = new Date();
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate());

  const day = now.getDay();
  const diffToMonday = day === 0 ? 6 : day - 1;
  const startOfWeek = new Date(now.getFullYear(), now.getMonth(), now.getDate() - diffToMonday);

  const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1);
  const startOfYear = new Date(now.getFullYear(), 0, 1);

  return items.filter((item) => {
    if (!item.createdAt) return false;
    const d = new Date(item.createdAt);
    if (isNaN(d.getTime())) return false;

    if (timeframe === 'today') {
      return d >= startOfToday;
    }
    if (timeframe === 'week') {
      return d >= startOfWeek;
    }
    if (timeframe === 'month') {
      return d >= startOfMonth;
    }
    if (timeframe === 'year') {
      return d >= startOfYear;
    }
    return true;
  });
};

/**
 * Filters only overdue issues
 */
export const filterOverdueIssues = (items) => {
  if (!items || !Array.isArray(items)) return [];
  return items.filter((item) => item.isOverdue === true);
};

/**
 * Computes live count badges for all timeframe options and overdue status
 */
export const getTimeframeCounts = (items) => {
  if (!items || !Array.isArray(items)) {
    return { all: 0, today: 0, week: 0, month: 0, year: 0, overdue: 0 };
  }

  const now = new Date();
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate());

  const day = now.getDay();
  const diffToMonday = day === 0 ? 6 : day - 1;
  const startOfWeek = new Date(now.getFullYear(), now.getMonth(), now.getDate() - diffToMonday);

  const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1);
  const startOfYear = new Date(now.getFullYear(), 0, 1);

  let today = 0, week = 0, month = 0, year = 0, overdue = 0;

  items.forEach((item) => {
    if (item.isOverdue) overdue++;
    if (!item.createdAt) return;
    const d = new Date(item.createdAt);
    if (isNaN(d.getTime())) return;

    if (d >= startOfToday) today++;
    if (d >= startOfWeek) week++;
    if (d >= startOfMonth) month++;
    if (d >= startOfYear) year++;
  });

  return {
    all: items.length,
    today,
    week,
    month,
    year,
    overdue,
  };
};

/**
 * Groups items into chronological sections like Microsoft Teams:
 * - today: Today
 * - week: This Week (earlier this week)
 * - month: Earlier This Month
 * - year: Earlier This Year
 * - older: Older Records
 */
export const groupItemsByTimeframe = (items) => {
  const groups = {
    today: [],
    week: [],
    month: [],
    year: [],
    older: [],
  };

  if (!items || !Array.isArray(items)) return groups;

  items.forEach((item) => {
    const bucket = getTimeBucket(item.createdAt);
    if (groups[bucket]) {
      groups[bucket].push(item);
    } else {
      groups.older.push(item);
    }
  });

  return groups;
};

/**
 * Metadata definition for each chronological bucket
 */
export const TIMEFRAME_SECTIONS = [
  {
    key: 'today',
    label: 'Today',
    description: 'Last 24 hours',
  },
  {
    key: 'week',
    label: 'This Week',
    description: 'Earlier this week',
  },
  {
    key: 'month',
    label: 'Earlier This Month',
    description: 'Earlier this month',
  },
  {
    key: 'year',
    label: 'Earlier This Year',
    description: 'Earlier this year',
  },
  {
    key: 'older',
    label: 'Older',
    description: 'Previous years',
  },
];
