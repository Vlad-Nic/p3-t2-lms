module.exports = {
    testEnvironment: "jsdom",
    setupFilesAfterEnv: ["<rootDir>/src/test/setupTests.js"],
    transform: {
        "^.+\\.[jt]sx?$": "babel-jest",
    },
    moduleNameMapper: {
        "\\.css$": "<rootDir>/src/test/styleMock.cjs",
    },
    testMatch: [
        "<rootDir>/src/**/*.test.{js,jsx}",
        "<rootDir>/src/**/*.spec.{js,jsx}",
    ],
};
