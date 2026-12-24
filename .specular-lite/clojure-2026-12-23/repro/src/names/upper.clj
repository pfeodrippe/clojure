(ns names.upper)
(defn button [label] [:button label])
(defn Button [props] [:Button-component props])
(defn run [] [(button "a") (Button {})])
