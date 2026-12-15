using System;
using UnityEngine;
using HokmIrani.Core;

/// <summary>
/// Runtime 3D blockout for the Unity client. It builds a playable-scene
/// presentation shell without requiring a hand-authored Unity scene.
/// Replace the generated room materials with licensed/Grok-approved assets
/// under Resources/Rooms and card textures under Resources/Cards.
/// </summary>
public sealed class HokmUnitySceneBootstrap : MonoBehaviour
{
    [Header("Scene")]
    [SerializeField] private bool buildOnStart = true;
    [SerializeField] private bool showAllFourHandsAsPreview = false;
    [SerializeField, Range(0.08f, 0.35f)] private float localCardSpacing = 0.145f;
    [SerializeField] private float cardWidth = 0.72f;
    [SerializeField] private float cardHeight = 1.05f;

    private Transform sceneRoot;
    private Material floorMat, wallMat, rugMat, tableMat, goldMat, chairMat, cardBackMat, cardFaceMat;

    private void Start()
    {
        if (buildOnStart) BuildScene();
    }

    [ContextMenu("Build Hokm Iranian 3D Scene")]
    public void BuildScene()
    {
        Transform old = transform.Find("GeneratedHokmScene");
        if (old != null)
        {
            if (Application.isPlaying) Destroy(old.gameObject);
            else DestroyImmediate(old.gameObject);
        }

        GameObject root = new GameObject("GeneratedHokmScene");
        root.transform.SetParent(transform, false);
        sceneRoot = root.transform;

        CreateMaterials();
        BuildRoom();
        BuildTable();
        BuildSeats();
        BuildCards();
        SetupCameraAndLighting();
    }

    private void CreateMaterials()
    {
        floorMat = MakeMaterial(new Color(0.24f, 0.16f, 0.11f));
        wallMat = MakeMaterial(new Color(0.72f, 0.61f, 0.46f));
        rugMat = MakeMaterial(new Color(0.38f, 0.055f, 0.065f));
        tableMat = MakeMaterial(new Color(0.20f, 0.075f, 0.035f));
        goldMat = MakeMaterial(new Color(0.72f, 0.49f, 0.16f));
        chairMat = MakeMaterial(new Color(0.28f, 0.12f, 0.055f));
        cardBackMat = MakeMaterial(new Color(0.12f, 0.20f, 0.34f));
        cardFaceMat = MakeMaterial(new Color(0.96f, 0.93f, 0.84f));
    }

    private Material MakeMaterial(Color color)
    {
        Shader shader = Shader.Find("Universal Render Pipeline/Lit");
        if (shader == null) shader = Shader.Find("Standard");
        if (shader == null) shader = Shader.Find("Unlit/Color");
        Material material = new Material(shader);
        material.color = color;
        return material;
    }

    private GameObject Primitive(string name, PrimitiveType type, Vector3 position,
        Vector3 scale, Material material, Quaternion rotation = default)
    {
        GameObject go = GameObject.CreatePrimitive(type);
        go.name = name;
        go.transform.SetParent(sceneRoot, false);
        go.transform.localPosition = position;
        go.transform.localScale = scale;
        go.transform.localRotation = rotation == default ? Quaternion.identity : rotation;
        Renderer renderer = go.GetComponent<Renderer>();
        if (renderer != null) renderer.sharedMaterial = material;
        Collider collider = go.GetComponent<Collider>();
        if (collider != null) Destroy(collider);
        return go;
    }

    private void BuildRoom()
    {
        Primitive("Stone floor", PrimitiveType.Cube, new Vector3(0, -0.18f, 0),
            new Vector3(14, 0.3f, 14), floorMat);
        Primitive("Back wall", PrimitiveType.Cube, new Vector3(0, 2.25f, 6.8f),
            new Vector3(14, 4.8f, 0.25f), wallMat);
        Primitive("Left wall", PrimitiveType.Cube, new Vector3(-6.8f, 2.25f, 0),
            new Vector3(0.25f, 4.8f, 14), wallMat);
        Primitive("Right wall", PrimitiveType.Cube, new Vector3(6.8f, 2.25f, 0),
            new Vector3(0.25f, 4.8f, 14), wallMat);

        Primitive("Persian rug", PrimitiveType.Cube, new Vector3(0, 0.005f, 0),
            new Vector3(7.4f, 0.035f, 6.2f), rugMat);
        Primitive("Rug gold border", PrimitiveType.Cube, new Vector3(0, 0.028f, 0),
            new Vector3(7.05f, 0.012f, 5.85f), goldMat);
        Primitive("Rug inset", PrimitiveType.Cube, new Vector3(0, 0.04f, 0),
            new Vector3(6.88f, 0.012f, 5.68f), rugMat);

        // A simple recessed feature wall and window establish an Iranian-house blockout.
        Primitive("Window recess", PrimitiveType.Cube, new Vector3(0, 2.2f, 6.62f),
            new Vector3(3.2f, 2.55f, 0.08f), chairMat);
        Primitive("Window light", PrimitiveType.Cube, new Vector3(0, 2.2f, 6.55f),
            new Vector3(2.85f, 2.2f, 0.06f), MakeMaterial(new Color(0.30f, 0.48f, 0.57f)));
        Primitive("Window vertical mullion", PrimitiveType.Cube, new Vector3(0, 2.2f, 6.48f),
            new Vector3(0.07f, 2.2f, 0.08f), goldMat);
        Primitive("Window horizontal mullion", PrimitiveType.Cube, new Vector3(0, 2.2f, 6.47f),
            new Vector3(2.85f, 0.07f, 0.08f), goldMat);
        Primitive("Ceiling beam", PrimitiveType.Cube, new Vector3(0, 4.55f, 0),
            new Vector3(13.5f, 0.16f, 13.5f), chairMat);
    }

    private void BuildTable()
    {
        Primitive("Table pedestal", PrimitiveType.Cylinder, new Vector3(0, 0.48f, 0),
            new Vector3(0.62f, 0.48f, 0.62f), chairMat);
        Primitive("Table top", PrimitiveType.Cylinder, new Vector3(0, 1.0f, 0),
            new Vector3(3.9f, 0.16f, 2.9f), tableMat);
        Primitive("Table gold rim", PrimitiveType.Cylinder, new Vector3(0, 1.095f, 0),
            new Vector3(3.96f, 0.025f, 2.96f), goldMat);
        Primitive("Table playing surface", PrimitiveType.Cylinder, new Vector3(0, 1.12f, 0),
            new Vector3(3.78f, 0.025f, 2.78f), rugMat);
    }

    private void BuildSeats()
    {
        Vector3[] positions =
        {
            new Vector3(0, 0.35f, -2.35f), new Vector3(2.65f, 0.35f, 0),
            new Vector3(0, 0.35f, 2.35f), new Vector3(-2.65f, 0.35f, 0)
        };
        for (int i = 0; i < positions.Length; i++)
        {
            Vector3 p = positions[i];
            Primitive("Seat " + i, PrimitiveType.Cylinder,
                p, new Vector3(1.05f, 0.28f, 1.05f), chairMat);
            Primitive("Seat back " + i, PrimitiveType.Cube,
                p + new Vector3(0, 0.68f, i == 0 ? -0.42f : i == 2 ? 0.42f : 0),
                i % 2 == 0 ? new Vector3(1.0f, 0.85f, 0.16f) : new Vector3(0.16f, 0.85f, 1.0f),
                goldMat);
        }
    }

    private void BuildCards()
    {
        var deck = HokmRules.CreateStandardDeck();
        var hands = HokmDealer.Deal(deck, 20261215u);

        for (int player = 0; player < HokmRules.PlayerCount; player++)
        {
            for (int i = 0; i < HokmRules.CardsPerPlayer; i++)
            {
                HokmCard card = hands[player][i];
                bool faceUp = player == 0 || showAllFourHandsAsPreview;
                Vector3 pos;
                Quaternion rot;

                if (player == 0)
                {
                    float x = (i - 6) * localCardSpacing;
                    pos = new Vector3(x, 1.19f + Mathf.Abs(i - 6) * 0.006f, -1.12f - Mathf.Abs(i - 6) * 0.018f);
                    rot = Quaternion.Euler(0, 0, (i - 6) * -1.25f);
                }
                else if (player == 1)
                {
                    pos = new Vector3(1.28f, 1.19f + i * 0.002f, (i - 6) * 0.055f);
                    rot = Quaternion.Euler(0, 0, 90);
                }
                else if (player == 2)
                {
                    pos = new Vector3((6 - i) * 0.035f, 1.19f + i * 0.002f, 0.85f);
                    rot = Quaternion.Euler(0, 0, 180);
                }
                else
                {
                    pos = new Vector3(-1.28f, 1.19f + i * 0.002f, (6 - i) * 0.055f);
                    rot = Quaternion.Euler(0, 0, -90);
                }

                CreateCard("P" + player + "_Card_" + card.Id, card, pos, rot, faceUp);
            }
        }
    }

    private void CreateCard(string objectName, HokmCard card, Vector3 position,
        Quaternion rotation, bool faceUp)
    {
        GameObject cardObject = new GameObject(objectName);
        cardObject.transform.SetParent(sceneRoot, false);
        cardObject.transform.localPosition = position;
        cardObject.transform.localRotation = rotation;

        GameObject face = GameObject.CreatePrimitive(PrimitiveType.Quad);
        face.name = "Card face";
        face.transform.SetParent(cardObject.transform, false);
        face.transform.localPosition = Vector3.zero;
        face.transform.localRotation = Quaternion.Euler(-90, 0, 0);
        face.transform.localScale = new Vector3(cardWidth, cardHeight, 1);
        Collider col = face.GetComponent<Collider>();
        if (col != null) Destroy(col);

        Renderer renderer = face.GetComponent<Renderer>();
        Texture2D texture = faceUp
            ? Resources.Load<Texture2D>("Cards/" + (int)card.Suit + "-" + card.Rank)
            : Resources.Load<Texture2D>("Cards/back");
        Material material = new Material(faceUp ? cardFaceMat : cardBackMat);
        if (texture != null) material.mainTexture = texture;
        renderer.sharedMaterial = material;

        if (faceUp && texture == null)
        {
            string rank = card.Rank == 14 ? "A" : card.Rank == 13 ? "K" :
                card.Rank == 12 ? "Q" : card.Rank == 11 ? "J" : card.Rank.ToString();
            string suit = card.Suit == CardSuit.Hearts ? "♥" :
                card.Suit == CardSuit.Diamonds ? "♦" :
                card.Suit == CardSuit.Clubs ? "♣" : "♠";
            Color ink = card.Suit == CardSuit.Hearts || card.Suit == CardSuit.Diamonds
                ? new Color(0.72f, 0.08f, 0.10f) : new Color(0.06f, 0.08f, 0.10f);
            CreateCardLabel(cardObject.transform, rank + "\n" + suit, ink);
        }
        else if (!faceUp && texture == null)
        {
            CreateCardLabel(cardObject.transform, "H", goldMat.color);
        }
    }

    private void CreateCardLabel(Transform parent, string value, Color color)
    {
        GameObject label = new GameObject("Fallback card mark");
        label.transform.SetParent(parent, false);
        label.transform.localPosition = new Vector3(-cardWidth * 0.32f, 0.012f, -cardHeight * 0.34f);
        label.transform.localRotation = Quaternion.Euler(90, 0, 0);
        TextMesh text = label.AddComponent<TextMesh>();
        text.text = value;
        text.anchor = TextAnchor.MiddleCenter;
        text.alignment = TextAlignment.Center;
        text.fontSize = 48;
        text.characterSize = 0.012f;
        text.color = color;
    }

    private void SetupCameraAndLighting()
    {
        Camera camera = Camera.main;
        if (camera == null)
        {
            GameObject cameraObject = new GameObject("Main Camera");
            cameraObject.tag = "MainCamera";
            camera = cameraObject.AddComponent<Camera>();
        }

        camera.transform.position = new Vector3(0, 7.8f, -8.8f);
        camera.transform.LookAt(new Vector3(0, 0.7f, 0));
        camera.fieldOfView = 42f;
        camera.clearFlags = CameraClearFlags.SolidColor;
        camera.backgroundColor = new Color(0.08f, 0.055f, 0.04f);

        Light key = FindObjectOfType<Light>();
        if (key == null)
        {
            GameObject lightObject = new GameObject("Warm room key light");
            key = lightObject.AddComponent<Light>();
        }
        key.type = LightType.Directional;
        key.intensity = 1.15f;
        key.color = new Color(1.0f, 0.82f, 0.62f);
        key.transform.rotation = Quaternion.Euler(48, -28, 0);

        RenderSettings.ambientLight = new Color(0.45f, 0.39f, 0.31f);
    }
}
