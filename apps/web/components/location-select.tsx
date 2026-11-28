"use client";

import { useState } from "react";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { selectClass } from "@/components/housing-ui";
import { OTHER_CITY, STATE_CODES, US_STATES, formatLocation, parseLocation } from "@/lib/locations";

/**
 * State + city dropdowns that produce one "City, ST" string.
 * `allowAny` (filters) permits choosing a state with no city, or nothing at all.
 */
export function LocationSelect({ idPrefix, value, onChange, allowAny = false, required = false }: {
  idPrefix: string; value: string; onChange: (value: string) => void; allowAny?: boolean; required?: boolean;
}) {
  const parsed = parseLocation(value);
  const [state, setState] = useState(parsed.state);
  const known = state ? US_STATES[state]?.cities ?? [] : [];
  const cityIsKnown = known.includes(parsed.city);
  const [other, setOther] = useState(Boolean(parsed.city) && !cityIsKnown);
  const selectValue = other ? OTHER_CITY : parsed.city;

  function changeState(next: string) {
    setState(next);
    setOther(false);
    onChange(next ? formatLocation("", next) : "");
  }
  function changeCity(next: string) {
    if (next === OTHER_CITY) { setOther(true); onChange(formatLocation("", state)); return; }
    setOther(false);
    onChange(next ? formatLocation(next, state) : formatLocation("", state));
  }
  function typeCity(next: string) { onChange(formatLocation(next, state)); }

  return <>
    <div>
      <Label htmlFor={`${idPrefix}-state`}>State{required ? " *" : ""}</Label>
      <select id={`${idPrefix}-state`} className={selectClass} value={state} onChange={(e) => changeState(e.target.value)}>
        <option value="">{allowAny ? "Any state" : "Select a state"}</option>
        {STATE_CODES.map((code) => <option key={code} value={code}>{US_STATES[code].name}</option>)}
      </select>
    </div>
    <div>
      <Label htmlFor={`${idPrefix}-city`}>City{required ? " *" : ""}</Label>
      <select id={`${idPrefix}-city`} className={selectClass} value={selectValue} disabled={!state} onChange={(e) => changeCity(e.target.value)}>
        <option value="">{allowAny ? "Any city" : "Select a city"}</option>
        {known.map((city) => <option key={city} value={city}>{city}</option>)}
        <option value={OTHER_CITY}>Other city…</option>
      </select>
      {other && <Input aria-label="City name" className="mt-2" placeholder="Type the city name" value={parsed.city} onChange={(e) => typeCity(e.target.value)} />}
    </div>
  </>;
}
