/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        merchant: "#087F5B",
        merchantSecondary: "#16A34A",
      },
    },
  },
  plugins: [],
};
