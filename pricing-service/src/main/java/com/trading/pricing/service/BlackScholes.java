package com.trading.pricing.service;

/**
 * Black-Scholes option pricing utility.
 * Pure static utility class with no Spring dependencies.
 * Provides option pricing calculations using the Black-Scholes-Merton model.
 */
public final class BlackScholes {

    private BlackScholes() {
        // Utility class - no instantiation
    }

    /**
     * Cumulative normal distribution function (CDF of standard normal).
     * Uses Abramowitz & Stegun approximation with 7 coefficients.
     * Error bounds: |error| < 7.5e-8
     *
     * @param z Standard normal variable
     * @return Cumulative probability P(Z <= z)
     */
    public static double cumulativeNormal(double z) {
        if (z > 6.0)
            return 1.0;
        if (z < -6.0)
            return 0.0;

        // Abramowitz & Stegun approximation
        double b1 = 0.319381530;
        double b2 = -0.356563782;
        double b3 = 1.781477937;
        double b4 = -1.821255978;
        double b5 = 1.330274429;

        double p = 0.2316419;
        double c = 0.39894228;

        double absZ = Math.abs(z);
        double t = 1.0 / (1.0 + p * absZ);
        double t2 = t * t;
        double t3 = t2 * t;
        double t4 = t3 * t;
        double t5 = t4 * t;

        double numerator = 1.0 + b1 * t + b2 * t2 + b3 * t3 + b4 * t4 + b5 * t5;
        double coefficient = c * Math.exp(-0.5 * z * z);
        double normal = 1.0 - coefficient * numerator;

        return z >= 0.0 ? normal : 1.0 - normal;
    }

    /**
     * Call option price using Black-Scholes formula.
     * Includes numerical stability checks for edge cases.
     *
     * @param S     Current spot price
     * @param K     Strike price
     * @param T     Time to expiry (years)
     * @param r     Risk-free rate (annual)
     * @param sigma Volatility (annual)
     * @return Call option price (or 0 if inputs invalid)
     */
    public static double callPrice(double S, double K, double T, double r, double sigma) {
        // Numerical stability: validate inputs
        if (S <= 0 || K <= 0 || sigma <= 0) {
            return 0.0;
        }

        if (T <= 0) {
            return Math.max(S - K, 0);
        }

        double sigmaSqrt = sigma * Math.sqrt(T);
        double numerator = Math.log(S / K) + (r + 0.5 * sigma * sigma) * T;
        double d1 = numerator / sigmaSqrt;
        double d2 = d1 - sigmaSqrt;

        double Nd1 = cumulativeNormal(d1);
        double Nd2 = cumulativeNormal(d2);

        double callPrice = S * Nd1 - K * Math.exp(-r * T) * Nd2;
        return Math.max(callPrice, 0);
    }

    /**
     * Put option price using Black-Scholes formula.
     * Via put-call parity: put = call - S + K*e^(-r*T)
     * Includes numerical stability checks for edge cases.
     *
     * @param S     Current spot price
     * @param K     Strike price
     * @param T     Time to expiry (years)
     * @param r     Risk-free rate (annual)
     * @param sigma Volatility (annual)
     * @return Put option price (or 0 if inputs invalid)
     */
    public static double putPrice(double S, double K, double T, double r, double sigma) {
        // Numerical stability: validate inputs
        if (S <= 0 || K <= 0 || sigma <= 0) {
            return 0.0;
        }

        if (T <= 0) {
            return Math.max(K - S, 0);
        }

        double callPx = callPrice(S, K, T, r, sigma);
        double putPx = callPx - S + K * Math.exp(-r * T);
        return Math.max(putPx, 0);
    }

    /**
     * Self-test main method.
     * Tests Black-Scholes with S=100, K=100, T=1, r=0.05, sigma=0.20
     * Expected: callPrice ≈ 10.45, putPrice ≈ 5.57
     */
    public static void main(String[] args) {
        double S = 100.0;
        double K = 100.0;
        double T = 1.0;
        double r = 0.05;
        double sigma = 0.20;

        double call = callPrice(S, K, T, r, sigma);
        double put = putPrice(S, K, T, r, sigma);

        System.out.println("Black-Scholes Self-Test");
        System.out.println("=======================");
        System.out.printf("Spot Price (S):        %.2f%n", S);
        System.out.printf("Strike Price (K):      %.2f%n", K);
        System.out.printf("Time to Expiry (T):    %.2f years%n", T);
        System.out.printf("Risk-Free Rate (r):    %.2f%%%n", r * 100);
        System.out.printf("Volatility (σ):        %.2f%%%n", sigma * 100);
        System.out.println();
        System.out.printf("Call Option Price:     %.2f (expected ~10.45)%n", call);
        System.out.printf("Put Option Price:      %.2f (expected ~5.57)%n", put);

        // Put-Call Parity verification
        double parity = call - put - S + K * Math.exp(-r * T);
        System.out.printf("Put-Call Parity Check: %.6f (should be ~0)%n", parity);
    }
}
