let onUnauthorized = () => {};

// App registers a callback here, so any protected request that comes back 401
// (for example after the server session expired) sends the user back to the login form
export const setUnauthorizedHandler = (handler) => {
  onUnauthorized = handler;
};

const failIfNotOk = (response, message) => {
  if (response.status === 401) {
    onUnauthorized();
    throw Error("Your session has expired, please log in again");
  }
  if (response.status < 200 || response.status >= 300) {
    throw Error(message);
  }
};

// the server sets this cookie on every response; echoing it in a header proves the request
// comes from our own page, since another site cannot read our cookies
const csrfHeaders = () => {
  const cookie = document.cookie
    .split("; ")
    .find((entry) => entry.startsWith("XSRF-TOKEN="));
  return cookie ? { "X-XSRF-TOKEN": decodeURIComponent(cookie.split("=")[1]) } : {};
};

export const login = (credentials) => {
  // Spring Security's form login reads the parameters from the request body,
  // so the password never appears in the URL or in access logs
  return fetch("/login", {
    method: "POST",
    headers: csrfHeaders(),
    body: new URLSearchParams({
      username: credentials.username,
      password: credentials.password,
    }),
  }).then((response) => {
    if (response.status === 429) {
      throw Error("Too many failed attempts, please try again later");
    }
    if (response.status < 200 || response.status >= 300) {
      throw Error("Fail to log in");
    }
  }); // returns a promise
};

// resolves to true when the session cookie still belongs to a signed-in user
export const isSignedIn = () => {
  return fetch("/me").then((response) => {
    if (response.status === 401) {
      return false;
    }
    if (response.status < 200 || response.status >= 300) {
      throw Error("Fail to check the sign-in state");
    }
    return true;
  });
};

export const logout = () => {
  return fetch("/logout", { method: "POST", headers: csrfHeaders() }).then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("Fail to log out");
    }
  });
};

export const signup = (data) => {
  const signupUrl = "/signup";

  return fetch(signupUrl, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      ...csrfHeaders(),
    },
    body: JSON.stringify(data), // convert a JavaScript object (data) into a JSON string representation.
  }).then((response) => {
    if (response.status === 409) {
      throw Error("This email is already registered");
    }
    if (response.status < 200 || response.status >= 300) {
      throw Error("Fail to sign up");
    }
  });
};

export const getMenus = (restId) => {
  return fetch(`/restaurant/${restId}/menu`).then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("Fail to get menus");
    }

    return response.json(); // reads the response body and parses it as JSON, returns a promise that resolves with the result of parsing the body text as JSON
  });
};

/*

What's the difference between JSON and JS Object?
JSON - string, but it has the format of a obj i.e. {key: value}
- key: must be double quoted

JS Object - Object {key: value}
- key: double quoted?

*/

export const getRestaurants = () => {
  return fetch("/restaurants/menu").then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("Fail to get restaurants");
    }

    return response.json();
  });
};

export const getCart = () => {
  return fetch("/cart").then((response) => {
    failIfNotOk(response, "Fail to get shopping cart data");

    return response.json();
  });
};

export const checkout = () => {
  return fetch("/cart/checkout", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      ...csrfHeaders(),
    },
  }).then((response) => {
    failIfNotOk(response, "Fail to checkout");
  });
};

export const addItemToCart = (itemId) => {
  const payload = {
    menu_id: itemId,
  };

  return fetch(`/cart`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      ...csrfHeaders(),
    },
    body: JSON.stringify(payload),
  }).then((response) => {
    failIfNotOk(response, "Fail to add menu item to shopping cart");
  });
};
