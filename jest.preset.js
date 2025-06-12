const { workspaceRoot } = require('@nx/devkit');

module.exports = {
  testMatch: ['**/+(*.)+(spec|test).+(ts|js)?(x)'],
  transform: {
    '^.+\\.(ts|js|html)$': [
      'ts-jest',
      {
        tsconfig: '<rootDir>/tsconfig.spec.json',
      },
    ],
  },
  resolver: '@nx/jest/plugins/resolver',
  moduleFileExtensions: ['ts', 'js', 'html'],
  collectCoverageFrom: [
    '**/*.{ts,js}',
    '!jest.config.{ts,js}',
    '!**/node_modules/**',
  ],
  coverageReporters: ['html'],
  passWithNoTests: true,
  // Nx specific configuration
  rootDir: workspaceRoot,
};
