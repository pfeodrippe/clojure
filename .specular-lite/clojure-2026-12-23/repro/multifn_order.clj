;; 44. The same multimethod works or throws depending on the identity hashes of the classes, which change from run to run.
;; Here the same definitions are made 200 times with new classes. The method for Report is better than all others, so no preference is missing.
(println (clojure-version))
(defn once [i]
  (let [n #(symbol (str "shapes." % i))]
    (eval `(do (gen-interface :name ~(n "Document"))
               (gen-interface :name ~(n "Printable") :extends [~(n "Document")])
               (gen-interface :name ~(n "Sendable") :extends [~(n "Document")])
               (gen-interface :name ~(n "Report") :extends [~(n "Printable") ~(n "Sendable")])))
    (let [m (symbol (str "handle" i))]
      (eval `(do (defmulti ~m class)
                 (defmethod ~m ~(n "Document") [~'_] :document) (defmethod ~m ~(n "Printable") [~'_] :printable)
                 (defmethod ~m ~(n "Sendable") [~'_] :sendable) (defmethod ~m ~(n "Report") [~'_] :report)))
      (eval `(try (~m (reify ~(n "Report"))) (catch IllegalArgumentException ~'t (if (re-find #"neither is preferred" (ex-message ~'t)) :THROWS-neither-is-preferred (ex-message ~'t))))))))
(println (frequencies (map once (range 200))))
