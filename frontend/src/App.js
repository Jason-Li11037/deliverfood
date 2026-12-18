import { Button, Layout, message, Spin, Typography } from "antd";
import { useEffect, useState } from "react";
import FoodList from "./components/FoodList";
import LoginForm from "./components/LoginForm";
import MyCart from "./components/MyCart";
import SignupForm from "./components/SignupForm";
import { isSignedIn, logout, setUnauthorizedHandler } from "./utils";

const { Header, Content } = Layout;
const { Title } = Typography;

function App() {
  const [authed, setAuthed] = useState(); // undefined until the server has been asked

  // the server's session is the source of truth, so a page reload keeps the user signed in
  useEffect(() => {
    isSignedIn()
      .then(setAuthed)
      .catch((err) => {
        message.error(err.message);
        setAuthed(false);
      });
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => setAuthed(false));
    return () => setUnauthorizedHandler(() => {});
  }, []);

  const onLogout = () => {
    logout()
      .then(() => setAuthed(false))
      .catch((err) => message.error(err.message));
  };

  const renderContent = () => {
    if (authed === undefined) {
      return <Spin />;
    }
    return authed ? (
      <FoodList />
    ) : (
      <LoginForm onSuccess={() => setAuthed(true)} />
    );
  };

  return (
    <Layout style={{ height: "100vh" }}>
      <Header>
        <div
          className="header"
          style={{ display: "flex", justifyContent: "space-between" }}
        >
          <Title
            level={2}
            style={{ color: "white", lineHeight: "inherit", marginBottom: 0 }}
          >
            Deliver Food
          </Title>
          <div>
            {authed === true && (
              <>
                <MyCart />
                <Button shape="round" style={{ marginLeft: 8 }} onClick={onLogout}>
                  Log out
                </Button>
              </>
            )}
            {authed === false && <SignupForm />}
          </div>
        </div>
      </Header>
      <Content
        style={{
          padding: "50px",
          maxHeight: "calc(100% - 64px)",
          overflowY: "auto",
        }}
      >
        {renderContent()}
      </Content>
    </Layout>
  );
}

export default App;
