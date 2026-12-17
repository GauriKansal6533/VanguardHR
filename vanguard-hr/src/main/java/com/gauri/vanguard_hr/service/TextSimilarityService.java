package com.gauri.vanguard_hr.service;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TextSimilarityService {

    private static final Pattern TOKEN_PATTERN =
            Pattern.compile("[a-zA-Z0-9]+");

    private static final Set<String> STOPWORDS = Set.of(
            "a", "an", "the", "and", "or", "but", "is", "are", "was", "were",
            "to", "of", "in", "on", "at", "for", "with", "by", "as", "be",
            "this", "that", "it", "from", "will", "has", "have", "had"
    );

    public double computeCosineSimilarity(
            String textA,
            String textB) {

        List<String> tokensA = tokenize(textA);
        List<String> tokensB = tokenize(textB);

        Map<String, Double> tfA = termFrequency(tokensA);
        Map<String, Double> tfB = termFrequency(tokensB);

        Set<String> vocabulary = new HashSet<>();
        vocabulary.addAll(tfA.keySet());
        vocabulary.addAll(tfB.keySet());

        Map<String, Double> idf =
                computeIdf(vocabulary, List.of(tfA, tfB));

        Map<String, Double> tfidfA =
                applyIdf(tfA, idf);

        Map<String, Double> tfidfB =
                applyIdf(tfB, idf);

        return cosineSimilarity(
                tfidfA,
                tfidfB,
                vocabulary
        );
    }

    private List<String> tokenize(String text) {

        if (text == null) {
            return List.of();
        }

        List<String> tokens = new ArrayList<>();

        Matcher matcher =
                TOKEN_PATTERN.matcher(text.toLowerCase());

        while (matcher.find()) {

            String token = matcher.group();

            if (!STOPWORDS.contains(token)
                    && token.length() > 1) {

                tokens.add(token);
            }
        }

        return tokens;
    }

    private Map<String, Double> termFrequency(
            List<String> tokens) {

        Map<String, Double> tf = new HashMap<>();

        for (String token : tokens) {

            tf.merge(
                    token,
                    1.0,
                    Double::sum
            );
        }

        int totalTokens = tokens.size();

        if (totalTokens == 0) {
            return tf;
        }

        tf.replaceAll(
                (term, count) ->
                        count / totalTokens
        );

        return tf;
    }

    private Map<String, Double> computeIdf(
            Set<String> vocabulary,
            List<Map<String, Double>> tfVectors) {

        Map<String, Double> idf =
                new HashMap<>();

        int numDocs = tfVectors.size();

        for (String term : vocabulary) {

            long docsContainingTerm =
                    tfVectors.stream()
                            .filter(tf ->
                                    tf.containsKey(term))
                            .count();

            idf.put(
                    term,
                    Math.log(
                            (double) numDocs
                                    / (1.0 + docsContainingTerm)
                    ) + 1.0
            );
        }

        return idf;
    }

    private Map<String, Double> applyIdf(
            Map<String, Double> tf,
            Map<String, Double> idf) {

        Map<String, Double> tfidf =
                new HashMap<>();

        for (var entry : tf.entrySet()) {

            tfidf.put(
                    entry.getKey(),
                    entry.getValue()
                            * idf.getOrDefault(
                            entry.getKey(),
                            0.0
                    )
            );
        }

        return tfidf;
    }

    private double cosineSimilarity(
            Map<String, Double> vecA,
            Map<String, Double> vecB,
            Set<String> vocabulary) {

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (String term : vocabulary) {

            double a =
                    vecA.getOrDefault(term, 0.0);

            double b =
                    vecB.getOrDefault(term, 0.0);

            dotProduct += a * b;

            normA += a * a;

            normB += b * b;
        }

        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }

        return dotProduct
                / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}