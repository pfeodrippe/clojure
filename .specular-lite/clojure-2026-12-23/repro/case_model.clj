;; no bug expected: random `case` forms against a cond with =, with mixed constants, colliding hashes and list tests
(println (clojure-version))
(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %)))
      coll ["Aa" "BB" "AaAa" "BBBB" "AaBB" "C#" "Bb"]
      ints [0 1 -1 2 3 7 8 31 32 33 63 64 65 127 128 255 256 1023 1024 65535 65536 Integer/MAX_VALUE Integer/MIN_VALUE Long/MAX_VALUE Long/MIN_VALUE 4294967296 4294967297 -4294967296 (inc Integer/MAX_VALUE) (dec Integer/MIN_VALUE)]
      base [#(pick ints) #(- (ri 40) 20) #(pick coll) #(str (char (+ 97 (ri 5)))) #(keyword (pick coll)) #(char (+ 60 (ri 40))) #(pick [true false nil 1.0 1.5 0.0 1N 2N 1.0M 3/2]) #(symbol (pick coll))]
      one (fn one [d] (case (ri (if (pos? d) 10 8)) 8 (vec (repeatedly (ri 3) #(one (dec d)))) 9 (into {} (repeatedly (ri 3) (fn [] [(one 0) (one 0)]))) ((pick base))))
      kinds [#((nth base 0)) #((nth base 1)) #(or ((nth base 0)) 0) #((nth base 2)) #((nth base 4)) #((nth base 5)) #(one 1)]
      q (fn [x] (cond (nil? x) nil (symbol? x) x (coll? x) x :else x))
      bad (atom 0) n (atom 0) errs (atom {})]
  (dotimes [_ 6000]
    (let [k (pick kinds) consts (distinct (repeatedly (inc (ri 12)) k))
          ;; no two constants may be = to each other
          consts (reduce (fn [a c] (if (some #(= % c) a) a (conj a c))) [] consts)
          groups (loop [cs consts out []] (if (seq cs) (let [m (inc (ri 3))] (recur (drop m cs) (conj out (vec (take m cs))))) out))
          clauses (mapcat (fn [i g] [(if (and (= 1 (count g)) (not (symbol? (first g)))) (first g) (apply list g)) i]) (range) groups)
          wrap (pick [identity identity #(list 'long %) #(list 'int %)]) prim? (not (identical? wrap identity)) ok? (fn [x] (or (not prim?) (and (int? x) (<= Integer/MIN_VALUE x Integer/MAX_VALUE))))
          form (list 'fn ['x] (concat (list 'case (if prim? (wrap 'x) 'x)) clauses [:none]))
          inputs (filter ok? (concat consts (repeatedly 10 k) (map #(if (int? %) (unchecked-add 1 (long %)) %) consts) (when-not prim? [nil 1 1N (int 1) 1.0 "Aa" :Aa \A (java.math.BigInteger/ONE) (short 1) (byte 1)])))]
      (try
        (let [f (eval form)]
          (doseq [x inputs :let [want (or (first (keep-indexed (fn [i g] (when (some #(= % x) g) i)) groups)) :none) got (try (f x) (catch Throwable t [:threw (str t)]))]]
            (swap! n inc)
            (when (and (not= want got) (not (and (neg-int? x) (or prim? (not (instance? Long x)))))) ; known: CLJ-2275, Integer and Long hash negative numbers differently
              (when (< (swap! bad inc) 6) (prn :BAD form :input x (class x) :want want :got got)))))
        (catch Throwable t (when (< (count @errs) 4) (prn :NOCOMPILE form)) (swap! errs update (subs (str (ex-message (or (ex-cause t) t))) 0 (min 60 (count (str (ex-message (or (ex-cause t) t)))))) (fnil inc 0))))))
  (println "case forms 6000, inputs" @n "wrong" @bad "didn't compile" @errs))
