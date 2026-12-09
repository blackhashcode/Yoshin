import i18n from 'i18next'
import LanguageDetector from 'i18next-browser-languagedetector'
import { initReactI18next } from 'react-i18next'
import bn from './locales/bn.json'
import en from './locales/en.json'
import ja from './locales/ja.json'

export const LANGUAGES = [
  { code: 'en', label: 'English' },
  { code: 'bn', label: 'বাংলা' },
  { code: 'ja', label: '日本語' },
] as const

export const resources = {
  en: { translation: en },
  bn: { translation: bn },
  ja: { translation: ja },
}

void i18n
  .use(LanguageDetector)
  .use(initReactI18next)
  .init({
    resources,
    fallbackLng: 'en',
    supportedLngs: LANGUAGES.map((l) => l.code),
    interpolation: { escapeValue: false }, // React escapes already
    detection: { order: ['localStorage', 'navigator'], caches: ['localStorage'] },
  })

// Keep <html lang> in step so screen readers and fonts use the right language.
i18n.on('languageChanged', (lng) => {
  document.documentElement.lang = lng
})

export default i18n
