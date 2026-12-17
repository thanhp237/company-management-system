const trim = (value: string | undefined, fallback: string) => (value && value.trim() ? value.trim() : fallback).replace(/\/+$/, "");

export const API_BASE_URL = trim(import.meta.env.VITE_API_BASE_URL, "http://localhost:8080");
export const LEGACY_BASE_URL = trim(import.meta.env.VITE_LEGACY_BASE_URL, API_BASE_URL);
