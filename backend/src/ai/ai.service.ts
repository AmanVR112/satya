import { ollamaClaimExtractor } from "./ollamaClaimExtractor";

export const aiService = {
  extractClaims: (text: string, signal?: AbortSignal) => {
    return ollamaClaimExtractor.extractClaims(text, signal);
  },
};
