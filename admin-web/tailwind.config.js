/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        merchant: "#0B6A5A",
        merchantSecondary: "#163E35",
      },
    },
  },
  plugins: [],
};
