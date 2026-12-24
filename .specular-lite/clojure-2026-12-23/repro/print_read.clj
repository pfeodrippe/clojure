;; print/read round trip and hash/= consistency over random values
(println (clojure-version))
(defrecord Rec [a b])
(def bads (atom {}))
(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %)))
      strs ["" "a" "a b" "\"" "\\" "\n" "é" "\u0000" "\u2028" "😀" "/" "a/b" ":" "#" "'" "~" ";x"]
      kws [:a :b :a/b :a/a :b/a :c.d/a :c.d/b :_ :_/a :a/_ :-1a :+ :a' :a# :a:b :a.b :a/b.c :true :nil]
      syms '[a b a/b a/a c.d/a _ a/_ + - -a +a a' a# a.b . / clojure.core// & % %1 x.]
      nums [0 1 -1 1N -1N 0N 1.0 -0.0 0.0 1.5 1e300 1e-300 1/2 -3/4 1.0M 1.00M 0M 1e10M -1.5E-10M 1e100M Long/MAX_VALUE Long/MIN_VALUE 9223372036854775808N ##Inf ##-Inf Double/MIN_VALUE (int 5) (short -5) (byte 7) (biginteger 77) (biginteger 9223372036854775808N) (java.util.concurrent.atomic.AtomicInteger. 3)]
      nums (butlast nums)
      misc [nil true false #inst "2020-01-01" #inst "1582-10-14T00:00:00.000-00:00" #inst "0001-01-01" #inst "9999-12-31T23:59:59.999-00:00" #uuid "00000000-0000-0000-0000-000000000001" \a \space \newline \u0000 \; \\ \" \é \tab \backspace \formfeed \return \( \,]
      leaf (fn [] (case (ri 7) 0 (pick strs) 1 (pick kws) 2 (pick syms) 3 (pick nums) 4 (pick misc) 5 (- (ri 100) 50) 6 (pick kws)))
      gen (fn gen [d] (if (zero? d) (leaf)
                        (case (ri 12) 0 (vec (repeatedly (ri 4) #(gen (dec d)))) 1 (apply list (repeatedly (ri 4) #(gen (dec d)))) 2 (into {} (repeatedly (ri 4) (fn [] [(gen (dec d)) (gen (dec d))])))
                          3 (into #{} (repeatedly (ri 4) #(gen (dec d)))) 4 (into {} (repeatedly (ri 4) (fn [] [(pick kws) (gen (dec d))]))) 5 (->Rec (gen (dec d)) (gen (dec d))) 6 (seq (repeatedly (inc (ri 3)) #(gen (dec d))))
                          7 (into {} (repeatedly (ri 4) (fn [] [(pick syms) (gen (dec d))]))) 8 (with-meta (vec (repeatedly (ri 3) leaf)) {(pick kws) (leaf)}) 9 (leaf) 10 (leaf) (leaf))))
      note (fn [k x more] (when (< (count (get @bads k)) 8) (swap! bads update k (fnil conj []) (let [s (str (pr-str x) more)] (subs s 0 (min 300 (count s)))))))
      odd? (fn [x] (some #(and (symbol? %) (contains? '#{. / x. a# a' _ a/_} %)) [x]))]
  (dotimes [_ 60000]
    (let [x (gen (ri 3))]
      (doseq [[k opts] {:plain {} :ns-maps {#'*print-namespace-maps* true} :meta {#'*print-meta* true} :dup {#'*print-dup* true}}]
        (let [s (try (with-bindings opts (pr-str x)) (catch Throwable t [(class t) (ex-message t)]))]
          (if (vector? s) (note [k :print-fails (first s)] nil [(class x) (second s)])
            (let [y (try (with-bindings {#'*read-eval* true} (read-string s)) (catch Throwable t [::fail (ex-message (or (ex-cause t) t))]))]
              (cond (and (vector? y) (= ::fail (first y))) (note [k :read-fails] x (str "  text " s "  " (second y)))
                    (not= x y) (note [k :different] x (str "  text " s "  read " (pr-str y)))
                    (not= (hash x) (hash y)) (note [k :hash] x (str " text " s " " (hash x) " " (hash y))))))
          (when (= k :plain) (let [y (try (clojure.edn/read-string {:readers {'user.Rec map->Rec}} s) (catch Throwable t [::fail (ex-message t)]))]
                               (cond (and (vector? y) (= ::fail (first y))) (note [:edn :read-fails] x (str "  " (second y))) (not= x y) (note [:edn :different] x (str " read " (pr-str y))))))))))
  (doseq [[k v] (sort-by (comp str key) @bads)] (println "==" k) (run! #(println "   " %) (distinct v))))
