// Consistent "City, ST" values for listings. No backend change: the existing
// `city` column stores the formatted value, and the API's contains-match city
// filter works for "Columbus, OH", "Columbus" or ", OH".
export const OTHER_CITY = "__other__";

export const US_STATES: Record<string, { name: string; cities: string[] }> = {
  AL: { name: "Alabama", cities: ["Birmingham", "Huntsville", "Mobile", "Montgomery", "Tuscaloosa", "Auburn"] },
  AK: { name: "Alaska", cities: ["Anchorage", "Fairbanks", "Juneau"] },
  AZ: { name: "Arizona", cities: ["Phoenix", "Tucson", "Tempe", "Mesa", "Scottsdale", "Flagstaff"] },
  AR: { name: "Arkansas", cities: ["Little Rock", "Fayetteville", "Jonesboro", "Conway"] },
  CA: { name: "California", cities: ["Los Angeles", "San Francisco", "San Diego", "San Jose", "Sacramento", "Berkeley", "Irvine", "Oakland", "Santa Barbara"] },
  CO: { name: "Colorado", cities: ["Denver", "Boulder", "Colorado Springs", "Fort Collins", "Aurora"] },
  CT: { name: "Connecticut", cities: ["New Haven", "Hartford", "Stamford", "Storrs"] },
  DE: { name: "Delaware", cities: ["Newark", "Wilmington", "Dover"] },
  DC: { name: "District of Columbia", cities: ["Washington"] },
  FL: { name: "Florida", cities: ["Miami", "Orlando", "Tampa", "Jacksonville", "Gainesville", "Tallahassee"] },
  GA: { name: "Georgia", cities: ["Atlanta", "Athens", "Savannah", "Augusta", "Macon"] },
  HI: { name: "Hawaii", cities: ["Honolulu", "Hilo"] },
  ID: { name: "Idaho", cities: ["Boise", "Moscow", "Pocatello"] },
  IL: { name: "Illinois", cities: ["Chicago", "Champaign", "Urbana", "Evanston", "Springfield", "Normal"] },
  IN: { name: "Indiana", cities: ["Indianapolis", "Bloomington", "West Lafayette", "South Bend", "Fort Wayne"] },
  IA: { name: "Iowa", cities: ["Des Moines", "Iowa City", "Ames", "Cedar Falls"] },
  KS: { name: "Kansas", cities: ["Kansas City", "Lawrence", "Manhattan", "Wichita"] },
  KY: { name: "Kentucky", cities: ["Louisville", "Lexington", "Bowling Green"] },
  LA: { name: "Louisiana", cities: ["New Orleans", "Baton Rouge", "Lafayette"] },
  ME: { name: "Maine", cities: ["Portland", "Orono", "Bangor"] },
  MD: { name: "Maryland", cities: ["Baltimore", "College Park", "Annapolis", "Bethesda"] },
  MA: { name: "Massachusetts", cities: ["Boston", "Cambridge", "Amherst", "Worcester", "Somerville"] },
  MI: { name: "Michigan", cities: ["Detroit", "Ann Arbor", "East Lansing", "Grand Rapids", "Kalamazoo"] },
  MN: { name: "Minnesota", cities: ["Minneapolis", "Saint Paul", "Duluth", "Rochester"] },
  MS: { name: "Mississippi", cities: ["Jackson", "Starkville", "Oxford", "Hattiesburg"] },
  MO: { name: "Missouri", cities: ["Saint Louis", "Kansas City", "Columbia", "Springfield"] },
  MT: { name: "Montana", cities: ["Missoula", "Bozeman", "Billings"] },
  NE: { name: "Nebraska", cities: ["Omaha", "Lincoln", "Kearney"] },
  NV: { name: "Nevada", cities: ["Las Vegas", "Reno", "Henderson"] },
  NH: { name: "New Hampshire", cities: ["Durham", "Manchester", "Hanover", "Concord"] },
  NJ: { name: "New Jersey", cities: ["Newark", "Jersey City", "New Brunswick", "Princeton", "Hoboken"] },
  NM: { name: "New Mexico", cities: ["Albuquerque", "Las Cruces", "Santa Fe"] },
  NY: { name: "New York", cities: ["New York", "Brooklyn", "Buffalo", "Albany", "Ithaca", "Rochester", "Syracuse"] },
  NC: { name: "North Carolina", cities: ["Charlotte", "Raleigh", "Durham", "Chapel Hill", "Greensboro", "Wilmington"] },
  ND: { name: "North Dakota", cities: ["Fargo", "Grand Forks", "Bismarck"] },
  OH: { name: "Ohio", cities: ["Columbus", "Cleveland", "Cincinnati", "Toledo", "Akron", "Dayton", "Athens", "Kent", "Oxford"] },
  OK: { name: "Oklahoma", cities: ["Oklahoma City", "Tulsa", "Norman", "Stillwater"] },
  OR: { name: "Oregon", cities: ["Portland", "Eugene", "Corvallis", "Salem"] },
  PA: { name: "Pennsylvania", cities: ["Philadelphia", "Pittsburgh", "State College", "Allentown", "Erie"] },
  RI: { name: "Rhode Island", cities: ["Providence", "Kingston", "Newport"] },
  SC: { name: "South Carolina", cities: ["Columbia", "Charleston", "Clemson", "Greenville"] },
  SD: { name: "South Dakota", cities: ["Sioux Falls", "Brookings", "Rapid City"] },
  TN: { name: "Tennessee", cities: ["Nashville", "Memphis", "Knoxville", "Chattanooga"] },
  TX: { name: "Texas", cities: ["Houston", "Austin", "Dallas", "San Antonio", "College Station", "Lubbock", "Fort Worth"] },
  UT: { name: "Utah", cities: ["Salt Lake City", "Provo", "Logan", "Ogden"] },
  VT: { name: "Vermont", cities: ["Burlington", "Montpelier"] },
  VA: { name: "Virginia", cities: ["Richmond", "Charlottesville", "Blacksburg", "Arlington", "Norfolk", "Fairfax"] },
  WA: { name: "Washington", cities: ["Seattle", "Spokane", "Pullman", "Bellingham", "Tacoma"] },
  WV: { name: "West Virginia", cities: ["Morgantown", "Charleston", "Huntington"] },
  WI: { name: "Wisconsin", cities: ["Madison", "Milwaukee", "Green Bay"] },
  WY: { name: "Wyoming", cities: ["Laramie", "Cheyenne", "Casper"] },
};

export const STATE_CODES = Object.keys(US_STATES).sort((a, b) => US_STATES[a].name.localeCompare(US_STATES[b].name));

export function formatLocation(city: string, state: string): string {
  const c = city.trim();
  if (!state) return c;
  return c ? `${c}, ${state}` : `, ${state}`;
}

/** Splits "Columbus, OH" into parts; unknown formats keep everything as city. */
export function parseLocation(value: string | undefined | null): { city: string; state: string } {
  const text = (value ?? "").trim();
  const match = /^(.*?),\s*([A-Za-z]{2})$/.exec(text);
  if (match && US_STATES[match[2].toUpperCase()]) return { city: match[1].trim(), state: match[2].toUpperCase() };
  return { city: text, state: "" };
}
