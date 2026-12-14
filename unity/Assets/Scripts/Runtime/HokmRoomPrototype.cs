using System.Collections.Generic;
using UnityEngine;
using UnityEngine.Rendering;

namespace HokmIrani.UnityClient
{
    /// <summary>
    /// Procedurally builds a lightweight 3D table-room proof of concept.
    /// Replace generated primitives with authored PBR prefabs as the art pipeline arrives.
    /// </summary>
    public sealed class HokmRoomPrototype : MonoBehaviour
    {
        [Range(0, 9)] public int roomStyle;
        [SerializeField] private bool createDemoCards = true;
        private readonly List<Material> runtimeMaterials = new List<Material>();

        private static readonly Color[] WallTones =
        {
            new Color(.48f,.25f,.16f), new Color(.72f,.59f,.39f),
            new Color(.22f,.30f,.29f), new Color(.53f,.36f,.25f),
            new Color(.34f,.23f,.18f), new Color(.70f,.63f,.49f),
            new Color(.24f,.27f,.34f), new Color(.49f,.31f,.20f),
            new Color(.63f,.48f,.31f), new Color(.31f,.22f,.19f)
        };

        private static readonly Color[] TableTones =
        {
            new Color(.20f,.075f,.035f), new Color(.32f,.15f,.07f),
            new Color(.13f,.10f,.07f), new Color(.27f,.12f,.055f),
            new Color(.18f,.09f,.045f), new Color(.38f,.22f,.11f),
            new Color(.12f,.13f,.15f), new Color(.24f,.12f,.06f),
            new Color(.34f,.19f,.08f), new Color(.16f,.075f,.04f)
        };

        private void Start()
        {
            // Stable target name for UnityPlayer.UnitySendMessage from the Android host.
            gameObject.name = "HokmRoomController";
            roomStyle = PlayerPrefs.GetInt("hokm.roomStyle", roomStyle);
            BuildRoom(roomStyle);
        }

        public void BuildRoom(int style)
        {
            roomStyle = Mathf.Clamp(style, 0, 9);
            for (int i = 0; i < runtimeMaterials.Count; i++)
                if (runtimeMaterials[i] != null) Destroy(runtimeMaterials[i]);
            runtimeMaterials.Clear();
            for (int i = transform.childCount - 1; i >= 0; i--)
                Destroy(transform.GetChild(i).gameObject);

            Color wall = WallTones[roomStyle];
            Color wood = TableTones[roomStyle];
            Material floorMat = MakeMaterial(new Color(.34f,.23f,.16f));
            Material wallMat = MakeMaterial(wall);
            Material woodMat = MakeMaterial(wood);
            Material goldMat = MakeMaterial(new Color(.72f,.49f,.17f), .55f);
            Material clothMat = MakeMaterial(new Color(.55f,.08f,.10f));
            Material cardBack = MakeMaterial(new Color(.035f,.105f,.24f), .18f);
            Material cardFace = MakeMaterial(new Color(.95f,.92f,.82f));
            Material cardAccent = MakeMaterial(new Color(.78f,.56f,.20f), .62f);

            CreatePrimitive(PrimitiveType.Cube, "Floor", new Vector3(0,-.12f,0),
                new Vector3(12,.2f,12), floorMat);
            CreatePrimitive(PrimitiveType.Cube, "Back wall", new Vector3(0,2.1f,5.7f),
                new Vector3(12,4.4f,.25f), wallMat);
            CreatePrimitive(PrimitiveType.Cube, "Left wall", new Vector3(-5.85f,2.1f,0),
                new Vector3(.25f,4.4f,11.5f), wallMat);
            CreatePrimitive(PrimitiveType.Cube, "Right wall", new Vector3(5.85f,2.1f,0),
                new Vector3(.25f,4.4f,11.5f), wallMat);

            // Persian-room architectural trim and a shallow arch-like feature.
            for (int x = -4; x <= 4; x += 2)
                CreatePrimitive(PrimitiveType.Cube, "Wall pilaster",
                    new Vector3(x,1.9f,5.48f), new Vector3(.09f,3.7f,.08f), goldMat);
            CreatePrimitive(PrimitiveType.Cube, "Upper cornice",
                new Vector3(0,3.95f,5.45f), new Vector3(11.5f,.14f,.18f), goldMat);
            CreatePrimitive(PrimitiveType.Cube, "Lower dado",
                new Vector3(0,.65f,5.45f), new Vector3(11.5f,.12f,.18f), goldMat);

            BuildArchitecture(roomStyle, wallMat, goldMat, woodMat, floorMat);

            // Central low table, legs and decorative rim.
            CreatePrimitive(PrimitiveType.Cylinder, "Table top", new Vector3(0,.82f,0),
                new Vector3(3.9f,.22f,2.65f), woodMat);
            CreatePrimitive(PrimitiveType.Cylinder, "Table inset", new Vector3(0,.945f,0),
                new Vector3(3.55f,.035f,2.30f), goldMat);
            CreatePrimitive(PrimitiveType.Cylinder, "Playing surface", new Vector3(0,.97f,0),
                new Vector3(3.38f,.025f,2.13f), clothMat);
            for (int x = -1; x <= 1; x += 2)
            for (int z = -1; z <= 1; z += 2)
                CreatePrimitive(PrimitiveType.Cylinder, "Table leg",
                    new Vector3(x*1.35f,.38f,z*.82f), new Vector3(.18f,.85f,.18f), woodMat);

            // Four distinct seating positions around the table.
            Seat(new Vector3(0,.35f,-2.05f), 0, woodMat, clothMat);
            Seat(new Vector3(0,.35f, 2.05f), 180, woodMat, clothMat);
            Seat(new Vector3(-2.75f,.35f,0), 90, woodMat, clothMat);
            Seat(new Vector3(2.75f,.35f,0), -90, woodMat, clothMat);

            if (createDemoCards)
            {
                List<HokmCard> demoDeck = HokmCardGameCore.CreateDeck();
                // Use a fresh deal seed in live play; fixed seeds remain available to unit tests.
                int dealSeed = UnityEngine.Random.Range(0, int.MaxValue);
                HokmCardGameCore.Shuffle(demoDeck, dealSeed);
                List<HokmCard>[] hands = HokmCardGameCore.Deal(demoDeck);
                for (int player = 0; player < HokmCardGameCore.PlayerCount; player++)
                for (int i = 0; i < HokmCardGameCore.CardsPerPlayer; i++)
                {
                    float offset = i - 6;
                    Vector3 position;
                    float angle;
                    switch (player)
                    {
                        case 0:
                            position = new Vector3(offset * .205f,1.0f,-.68f + i*.004f);
                            angle = offset * 1.15f;
                            break;
                        case 1:
                            position = new Vector3(-1.05f,1.0f,offset * .13f);
                            angle = 90f + offset * .9f;
                            break;
                        case 2:
                            position = new Vector3(offset * .205f,1.0f,.68f - i*.004f);
                            angle = 180f + offset * 1.15f;
                            break;
                        default:
                            position = new Vector3(1.05f,1.0f,offset * .13f);
                            angle = -90f + offset * .9f;
                            break;
                    }
                    CreateDemoCard(hands[player][i], position, angle,
                        cardFace, cardBack, cardAccent, player == 0);
                }
            }

            // Warm ambient light plus a soft overhead key.
            RenderSettings.ambientMode = AmbientMode.Flat;
            RenderSettings.ambientLight = new Color(.48f,.43f,.36f);
            var lightObject = new GameObject("Room key light");
            lightObject.transform.SetParent(transform, false);
            lightObject.transform.position = new Vector3(-2.5f,5f,-2f);
            var light = lightObject.AddComponent<Light>();
            light.type = LightType.Directional;
            light.intensity = 1.15f;
            light.color = new Color(1f,.86f,.69f);
            lightObject.transform.rotation = Quaternion.Euler(48f,-25f,0);

            var cameraObject = Camera.main != null ? Camera.main.gameObject : new GameObject("Main Camera");
            cameraObject.tag = "MainCamera";
            cameraObject.transform.position = new Vector3(0,5.2f,-7.3f);
            cameraObject.transform.rotation = Quaternion.Euler(32f,0,0);
            var camera = cameraObject.GetComponent<Camera>() ?? cameraObject.AddComponent<Camera>();
            camera.fieldOfView = 52f;
            camera.nearClipPlane = .1f;
            camera.farClipPlane = 100f;
            camera.clearFlags = CameraClearFlags.SolidColor;
            camera.backgroundColor = new Color(.09f,.07f,.055f);
        }


        private void OnDestroy()
        {
            for (int i = 0; i < runtimeMaterials.Count; i++)
                if (runtimeMaterials[i] != null) Destroy(runtimeMaterials[i]);
            runtimeMaterials.Clear();
        }

        private void CreateDemoCard(HokmCard card, Vector3 position, float angle,
            Material faceMaterial, Material backMaterial, Material accentMaterial, bool revealFace)
        {
            var root = CreatePrimitive(PrimitiveType.Cube, "Card " + card,
                position, new Vector3(.25f,.028f,.36f), revealFace ? faceMaterial : backMaterial);
            root.transform.localRotation = Quaternion.Euler(0, angle, 0);
            MakeChild(PrimitiveType.Cube, "Card inset " + card, root.transform,
                new Vector3(0,.52f,0), new Vector3(.90f,.08f,.90f),
                accentMaterial);

            if (!revealFace) return;
            // Keep the face glyph attached to its card transform. This makes the
            // rank/suit rotate and move as one object instead of drifting during
            // fan layout changes or when the room is rebuilt.
            var labelObject = new GameObject("Card face " + card);
            labelObject.transform.SetParent(root.transform, false);
            labelObject.transform.localPosition = new Vector3(0,.54f,0);
            labelObject.transform.localRotation = Quaternion.Euler(-90,0,0);
            var label = labelObject.AddComponent<TextMesh>();
            label.text = RankLabel(card.Rank) + " " + SuitLabel(card.Suit);
            label.anchor = TextAnchor.MiddleCenter;
            label.alignment = TextAlignment.Center;
            label.fontSize = 64;
            label.characterSize = .045f;
            label.richText = false;
            label.color = card.Suit == HokmSuit.Hearts || card.Suit == HokmSuit.Diamonds
                ? new Color(.72f,.035f,.055f) : new Color(.045f,.055f,.075f);
        }

        private static string RankLabel(int rank)
        {
            if (rank == 11) return "J";
            if (rank == 12) return "Q";
            if (rank == 13) return "K";
            if (rank == 14) return "A";
            return rank.ToString();
        }

        private static string SuitLabel(HokmSuit suit)
        {
            switch (suit)
            {
                case HokmSuit.Clubs: return "C";
                case HokmSuit.Diamonds: return "D";
                case HokmSuit.Hearts: return "H";
                default: return "S";
            }
        }

        /// <summary>Builds a visibly different architectural silhouette for each room preset.</summary>
        private void BuildArchitecture(int style, Material wall, Material trim, Material wood, Material floor)
        {
            Material accent = MakeMaterial(new Color(.12f,.29f,.25f));
            Material pale = MakeMaterial(new Color(.78f,.68f,.50f));
            Material blue = MakeMaterial(new Color(.10f,.27f,.43f), .12f);
            Material dark = MakeMaterial(new Color(.12f,.075f,.045f));

            switch (style)
            {
                case 0: // Qajar reception hall
                    for (int x=-4; x<=4; x+=2)
                    {
                        CreatePrimitive(PrimitiveType.Cylinder,"Qajar column",new Vector3(x,1.65f,5.25f),new Vector3(.28f,3.3f,.28f),pale);
                        CreatePrimitive(PrimitiveType.Cube,"Qajar capital",new Vector3(x,3.25f,5.25f),new Vector3(.62f,.22f,.62f),trim);
                    }
                    CreatePrimitive(PrimitiveType.Cube,"Qajar ceiling beam",new Vector3(0,4.15f,4.9f),new Vector3(11.5f,.22f,.7f),wood);
                    break;
                case 1: // Central courtyard house
                    for (int x=-4; x<=4; x+=2)
                    {
                        CreatePrimitive(PrimitiveType.Cube,"Courtyard window recess",new Vector3(x,2.1f,5.48f),new Vector3(1.05f,1.65f,.06f),dark);
                        CreatePrimitive(PrimitiveType.Cube,"Blue window panel",new Vector3(x,2.1f,5.40f),new Vector3(.78f,1.35f,.04f),blue);
                        CreatePrimitive(PrimitiveType.Cube,"Window lintel",new Vector3(x,3.02f,5.34f),new Vector3(1.2f,.13f,.15f),trim);
                    }
                    CreatePrimitive(PrimitiveType.Cylinder,"Courtyard fountain",new Vector3(4.5f,.18f,-3.9f),new Vector3(1.1f,.35f,1.1f),pale);
                    break;
                case 2: // Traditional teahouse
                    for (int z=-4; z<=4; z+=2)
                        CreatePrimitive(PrimitiveType.Cube,"Teahouse ceiling beam",new Vector3(0,4.12f,z),new Vector3(11.3f,.18f,.22f),dark);
                    for (int x=-4; x<=4; x+=2)
                        CreatePrimitive(PrimitiveType.Cube,"Teahouse lattice",new Vector3(x,2.0f,5.40f),new Vector3(.08f,2.7f,.08f),wood);
                    break;
                case 3: // Yazd adobe home
                    CreatePrimitive(PrimitiveType.Sphere,"Adobe ceiling dome",new Vector3(0,3.75f,1.5f),new Vector3(5.2f,1.25f,4.4f),wall);
                    for (int x=-4; x<=4; x+=2)
                        CreatePrimitive(PrimitiveType.Cube,"Adobe niche",new Vector3(x,1.7f,5.42f),new Vector3(.85f,1.8f,.12f),dark);
                    break;
                case 4: // Royal mirror hall
                    for (int x=-4; x<=4; x+=2)
                    {
                        CreatePrimitive(PrimitiveType.Cylinder,"Royal slender column",new Vector3(x,1.8f,5.25f),new Vector3(.18f,3.6f,.18f),trim);
                        CreatePrimitive(PrimitiveType.Cube,"Mirror panel",new Vector3(x,2.15f,5.40f),new Vector3(1.35f,2.0f,.035f),blue);
                    }
                    break;
                case 5: // Garden veranda
                    CreatePrimitive(PrimitiveType.Cube,"Veranda open lintel",new Vector3(0,3.6f,5.35f),new Vector3(11.2f,.3f,.35f),wood);
                    for (int x=-5; x<=5; x+=2)
                        CreatePrimitive(PrimitiveType.Cylinder,"Veranda post",new Vector3(x,1.8f,5.25f),new Vector3(.16f,3.6f,.16f),pale);
                    for (int x=-4; x<=4; x+=2)
                        CreatePrimitive(PrimitiveType.Cube,"Garden planter",new Vector3(x,.18f,4.7f),new Vector3(1.2f,.35f,.55f),accent);
                    break;
                case 6: // Old city merchant house
                    for (int x=-4; x<=4; x+=2)
                    {
                        CreatePrimitive(PrimitiveType.Cube,"Merchant alcove",new Vector3(x,2.0f,5.42f),new Vector3(1.25f,2.2f,.12f),dark);
                        CreatePrimitive(PrimitiveType.Cube,"Alcove shelf",new Vector3(x,1.0f,5.22f),new Vector3(1.3f,.12f,.45f),wood);
                    }
                    break;
                case 7: // Caravanserai
                    for (int x=-5; x<=5; x+=2)
                    {
                        CreatePrimitive(PrimitiveType.Cylinder,"Caravanserai pillar",new Vector3(x,1.9f,5.1f),new Vector3(.32f,3.8f,.32f),pale);
                        CreatePrimitive(PrimitiveType.Cube,"Caravanserai arch spring",new Vector3(x,3.65f,5.1f),new Vector3(1.0f,.25f,.45f),trim);
                    }
                    break;
                case 8: // Northern timber room
                    for (int y=1; y<=3; y++)
                        CreatePrimitive(PrimitiveType.Cube,"Timber wall band",new Vector3(0,y,5.40f),new Vector3(11.5f,.12f,.16f),dark);
                    for (int x=-5; x<=5; x+=2)
                        CreatePrimitive(PrimitiveType.Cube,"Timber upright",new Vector3(x,2.0f,5.38f),new Vector3(.14f,3.7f,.18f),wood);
                    break;
                case 9: // Grand Persian salon
                    CreatePrimitive(PrimitiveType.Cube,"Salon ceiling panel",new Vector3(0,4.15f,2.0f),new Vector3(10.5f,.18f,6.8f),wood);
                    for (int x=-4; x<=4; x+=2)
                    {
                        CreatePrimitive(PrimitiveType.Cylinder,"Salon column",new Vector3(x,1.9f,5.2f),new Vector3(.24f,3.8f,.24f),trim);
                        CreatePrimitive(PrimitiveType.Sphere,"Column ornament",new Vector3(x,3.82f,5.2f),new Vector3(.42f,.25f,.42f),pale);
                    }
                    break;
            }

            Material inlay = style % 2 == 0 ? trim : accent;
            for (int i=-4; i<=4; i+=2)
                CreatePrimitive(PrimitiveType.Cube,"Floor inlay",new Vector3(i,.005f,-4.8f),new Vector3(.055f,.012f,1.4f),inlay);
        }

        public void SelectRoom(int style)
        {
            roomStyle = Mathf.Clamp(style, 0, 9);
            PlayerPrefs.SetInt("hokm.roomStyle", roomStyle);
            BuildRoom(roomStyle);
        }

        /// <summary>
        /// UnitySendMessage entry point. Android host passes the selected room index as text.
        /// Example: UnityPlayer.UnitySendMessage("HokmRoomController", "SelectRoomFromAndroid", "4");
        /// </summary>
        public void SelectRoomFromAndroid(string styleValue)
        {
            if (!int.TryParse(styleValue, out int style))
                return;
            SelectRoom(style);
        }

        private void Seat(Vector3 position, float yaw, Material wood, Material fabric)
        {
            var root = new GameObject("Player seat");
            root.transform.SetParent(transform, false);
            root.transform.position = position;
            root.transform.rotation = Quaternion.Euler(0,yaw,0);
            MakeChild(PrimitiveType.Cube, "Seat base", root.transform,
                new Vector3(0,.18f,0), new Vector3(1.05f,.28f,.8f), wood);
            MakeChild(PrimitiveType.Cube, "Seat cushion", root.transform,
                new Vector3(0,.34f,0), new Vector3(.92f,.12f,.68f), fabric);
            MakeChild(PrimitiveType.Cube, "Seat back", root.transform,
                new Vector3(0,.72f,.34f), new Vector3(1.05f,.78f,.15f), wood);
        }

        private GameObject MakeChild(PrimitiveType type, string label, Transform parent,
            Vector3 position, Vector3 scale, Material material)
        {
            var go = GameObject.CreatePrimitive(type);
            go.name = label;
            go.transform.SetParent(parent, false);
            go.transform.localPosition = position;
            go.transform.localScale = scale;
            go.GetComponent<Renderer>().sharedMaterial = material;
            var collider = go.GetComponent<Collider>();
            if (collider != null) Destroy(collider);
            return go;
        }

        private GameObject CreatePrimitive(PrimitiveType type, string label,
            Vector3 position, Vector3 scale, Material material)
        {
            var go = MakeChild(type,label,transform,position,scale,material);
            return go;
        }

        private Material MakeMaterial(Color color, float metallic = 0f)
        {
            Shader shader = Shader.Find("Universal Render Pipeline/Lit") ??
                            Shader.Find("Standard");
            var material = new Material(shader);
            material.color = color;
            if (material.HasProperty("_Metallic")) material.SetFloat("_Metallic", metallic);
            if (material.HasProperty("_Smoothness")) material.SetFloat("_Smoothness", .28f);
            runtimeMaterials.Add(material);
            return material;
        }
    }
}
