module.exports = {
  root: true,
  env: { es6: true, node: true },
  extends: ["eslint:recommended"],
  rules: {
    "max-len": "off",
    "@typescript-eslint/no-non-null-assertion": "off",
  },
  parser: "@typescript-eslint/parser",
  parserOptions: { project: ["tsconfig.json"], sourceType: "module" },
  plugins: ["@typescript-eslint"],
  ignorePatterns: ["/lib/**/*"],
};