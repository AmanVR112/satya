export interface ExtractedClaim {
  attributes?: Partial<import("./claimDecomposer.types").ClaimAttributes>;
  claim: string;
  claimType: "FACTUAL" | "OPINION" | "QUESTION" | "OTHER";
  needsVerification: boolean;
}

export interface AIService {
  extractClaims(text: string): Promise<ExtractedClaim[]>;
}
