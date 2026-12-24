(println (clojure-version))
(import '[java.math BigDecimal BigInteger])
(defn frac [x] (cond (ratio? x) [(biginteger (numerator x)) (biginteger (denominator x))] (or (instance? Double x) (instance? Float x)) (frac (BigDecimal. (double x))) (decimal? x) (let [b ^BigDecimal x s (.scale b)] (if (pos? s) [(.unscaledValue b) (.pow BigInteger/TEN s)] [(.multiply (.unscaledValue b) (.pow BigInteger/TEN (- s))) BigInteger/ONE])) :else [(biginteger x) BigInteger/ONE]))
(defn fcmp [a b] (let [[an ad] (frac a) [bn bd] (frac b)] (Integer/signum (.compareTo (.multiply ^BigInteger an bd) (.multiply ^BigInteger bn ad)))))
(let [rnd (java.util.Random. 1) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %))) small #(- (ri 21) 10) bad (atom {}) n (atom 0)
      num #(case (ri 9) (0 1) (long (small)) 2 (/ (small) (inc (ri 9))) 3 (/ (double (small)) (pick [1 2 4 3 10])) 4 (bigdec (/ (double (small)) (pick [1 2 4 10]))) 5 (bigint (small)) 6 (biginteger (small)) 7 (pick [Long/MAX_VALUE Long/MIN_VALUE 9007199254740993 9007199254740992.0 (bigint 1e19) 1e19 1e300 0.1 0.1M 1/10 1/3 -0.0 0.0 0M 0.0M]) 8 (pick [(int (small)) (short (small)) (byte (small)) (float (/ (small) 4))]))
      tryv (fn [f] (try (f) (catch Throwable t (str (.getSimpleName (class t)) " " (ex-message t)))))]
  (dotimes [_ 200000]
    (let [a (num) b (num) c (fcmp a b) kinds [(.getSimpleName (class a)) (.getSimpleName (class b))]
          chk (fn [k want got] (swap! n inc) (when (not= want got) (swap! bad update [k (sort kinds) (if (string? got) (first (.split ^String got " ")) :value)] (fnil conj []) [a b :want want :got got])))
          fl? (some float? [a b])]
      ;; with a double or float the other side is converted to double, so only comparisons that are exact there count
      (when (or (not fl?) (and (= 0 (fcmp a (double a))) (= 0 (fcmp b (double b)))))
        (chk :< (neg? c) (tryv #(< a b))) (chk :<= (<= c 0) (tryv #(<= a b))) (chk :> (pos? c) (tryv #(> a b))) (chk :== (zero? c) (tryv #(== a b))) (chk :compare c (tryv #(Integer/signum (compare a b)))) (chk :max (if (neg? c) (frac b) (frac a)) (let [r (tryv #(max a b))] (if (string? r) r (frac r)))))
      (when (= a b) (chk :hash (hash a) (tryv #(hash b)))) (chk :sym (= a b) (tryv #(= b a)))
      (when-not fl? (let [q (tryv #(+ a b))] (chk :+ (let [[an ad] (frac a) [bn bd] (frac b)] (/ (+ (* (bigint an) bd) (* (bigint bn) ad)) (* (bigint ad) bd))) (if (string? q) q (let [[x y] (frac q)] (/ (bigint x) y))))))))
  (println @n (reduce + (map count (vals @bad)))) (doseq [[k v] (sort-by (comp str key) @bad)] (println k (count v) (pr-str (first v)))))
