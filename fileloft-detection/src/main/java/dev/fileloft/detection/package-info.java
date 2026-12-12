/**
 * Sensitive-data detection and masking for Fileloft: detectors (such as
 * emails, phone numbers and card numbers), validators, custom rules, and
 * masking strategies (redact, partial mask, hash, fake values).
 *
 * <p>Detected values are never logged; only counts and locations are
 * reported.
 */
package dev.fileloft.detection;
